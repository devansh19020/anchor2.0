import React, { createContext, useContext, useState, useEffect, useCallback, useRef } from 'react';
import { repositoryApi } from '../api/repositoryApi';
import { useAuth } from './AuthContext';

const RepositoryContext = createContext(null);

export function RepositoryProvider({ children }) {
  const { user, isAuthenticated } = useAuth();
  const userId = user ? user.userId : null;

  const [repositories, setRepositories] = useState(() => {
    if (!userId) return [];
    try {
      const cached = localStorage.getItem(`anchor_repos_${userId}`);
      return cached ? JSON.parse(cached) : [];
    } catch (e) {
      return [];
    }
  });

  const [selectedRepoId, setSelectedRepoId] = useState(() => {
    if (!userId) return null;
    return localStorage.getItem(`anchor_selected_repo_${userId}`) || null;
  });

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  
  // Track active polling intervals
  const pollTimersRef = useRef({});

  // Sync state to localStorage per user
  useEffect(() => {
    if (userId) {
      try {
        localStorage.setItem(`anchor_repos_${userId}`, JSON.stringify(repositories));
        if (selectedRepoId) {
          localStorage.setItem(`anchor_selected_repo_${userId}`, selectedRepoId);
        } else {
          localStorage.removeItem(`anchor_selected_repo_${userId}`);
        }
      } catch (e) {
        console.warn('Failed to sync repositories to localStorage', e);
      }
    }
  }, [repositories, selectedRepoId, userId]);

  // Fetch repositories from API
  const fetchRepositories = useCallback(async () => {
    if (!isAuthenticated) return;
    setLoading(true);
    setError(null);
    try {
      const data = await repositoryApi.getRepositories();
      setRepositories(data || []);
      // Keep the current selection if it still exists, otherwise select the first repo
      setSelectedRepoId((current) => {
        if (!data || data.length === 0) return null;
        return current && data.some((r) => r.id === current) ? current : data[0].id;
      });
    } catch (err) {
      console.error('Failed to fetch repositories:', err);
      setError(err.message || 'Failed to load repositories');
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated]);

  useEffect(() => {
    if (isAuthenticated) {
      fetchRepositories();
    } else {
      setRepositories([]);
      setSelectedRepoId(null);
    }
  }, [isAuthenticated, fetchRepositories]);


  // Update a single repo in state. Returns the previous state unchanged when
  // nothing differs, so identical poll results don't trigger re-renders.
  const updateRepoState = useCallback((repoId, updates) => {
    setRepositories((prev) => {
      let changed = false;
      const next = prev.map((r) => {
        if (r.id !== repoId) return r;
        const differs = Object.keys(updates).some((key) => r[key] !== updates[key]);
        if (!differs) return r;
        changed = true;
        return { ...r, ...updates };
      });
      return changed ? next : prev;
    });
  }, []);

  const stopPollingStatus = useCallback((repoId) => {
    if (pollTimersRef.current[repoId]) {
      clearInterval(pollTimersRef.current[repoId]);
      delete pollTimersRef.current[repoId];
    }
  }, []);

  // Poll status for a specific repository
  const startPollingStatus = useCallback(
    (repoId) => {
      // Already polling this repo: keep the existing timer
      if (pollTimersRef.current[repoId]) {
        return;
      }

      const poll = async () => {
        try {
          const statusData = await repositoryApi.getRepositoryStatus(repoId);
          const newStatus = statusData.status;

          // Stop polling if terminal state reached
          if (newStatus === 'READY' || newStatus === 'FAILED') {
            stopPollingStatus(repoId);
          }

          updateRepoState(repoId, {
            indexingStatus: newStatus,
            statusMessage: statusData.message,
            updatedAt: statusData.updatedAt,
          });
        } catch (err) {
          console.warn(`Polling failed for repo ${repoId}`, err);
        }
      };

      // Register the timer before the first request so a re-render
      // in between cannot start a second poller for the same repo
      pollTimersRef.current[repoId] = setInterval(poll, 2500);
      poll();
    },
    [updateRepoState, stopPollingStatus]
  );

  // Start polling repos that are still being processed, and stop polling
  // repos that finished or are no longer in the list. Only timers whose
  // repo changed are touched, so a status update does not restart polling.
  useEffect(() => {
    const pendingIds = new Set(
      repositories
        .filter((repo) => repo.indexingStatus === 'IMPORTING' || repo.indexingStatus === 'INDEXING')
        .map((repo) => repo.id)
    );

    Object.keys(pollTimersRef.current).forEach((repoId) => {
      if (!pendingIds.has(repoId)) {
        stopPollingStatus(repoId);
      }
    });

    pendingIds.forEach((repoId) => startPollingStatus(repoId));
  }, [repositories, startPollingStatus, stopPollingStatus]);

  // Clear every polling timer when the provider unmounts
  useEffect(() => {
    const timers = pollTimersRef.current;
    return () => {
      Object.keys(timers).forEach((repoId) => {
        clearInterval(timers[repoId]);
        delete timers[repoId];
      });
    };
  }, []);

  // Import repository action
  const importRepository = async (url) => {
    setError(null);
    const newRepo = await repositoryApi.importRepository(url);
    
    setRepositories((prev) => [newRepo, ...prev.filter((r) => r.id !== newRepo.id)]);
    setSelectedRepoId(newRepo.id);
    
    // Start polling immediately if not READY
    if (newRepo.indexingStatus !== 'READY' && newRepo.indexingStatus !== 'FAILED') {
      startPollingStatus(newRepo.id);
    }

    return newRepo;
  };

  const selectedRepo = repositories.find((r) => r.id === selectedRepoId) || null;

  const value = {
    repositories,
    selectedRepo,
    selectedRepoId,
    setSelectedRepoId,
    loading,
    error,
    fetchRepositories,
    importRepository,
  };

  return <RepositoryContext.Provider value={value}>{children}</RepositoryContext.Provider>;
}

export function useRepository() {
  const context = useContext(RepositoryContext);
  if (!context) {
    throw new Error('useRepository must be used within a RepositoryProvider');
  }
  return context;
}
