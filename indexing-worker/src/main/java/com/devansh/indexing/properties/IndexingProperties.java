package com.devansh.indexing.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "indexing")
public class IndexingProperties {

    /**
     * Version of the chunking and metadata format. Stored on every vector and
     * mixed into chunk ids; bump it when chunks change shape so a re-index
     * replaces every vector.
     */
    private int indexVersion = 2;

    private Topics topics = new Topics();

    public static class Topics {

        private String repositoryEvents = "repository.events";

        private String indexingStatus = "repository.indexing-status";

        public String getRepositoryEvents() {
            return repositoryEvents;
        }

        public void setRepositoryEvents(String repositoryEvents) {
            this.repositoryEvents = repositoryEvents;
        }

        public String getIndexingStatus() {
            return indexingStatus;
        }

        public void setIndexingStatus(String indexingStatus) {
            this.indexingStatus = indexingStatus;
        }
    }

    public int getIndexVersion() {
        return indexVersion;
    }

    public void setIndexVersion(int indexVersion) {
        this.indexVersion = indexVersion;
    }

    public Topics getTopics() {
        return topics;
    }

    public void setTopics(Topics topics) {
        this.topics = topics;
    }
}
