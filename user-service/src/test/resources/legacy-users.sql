-- The users table as Hibernate ddl-auto=update created it in public,
-- before Flyway. The V1 migration must move it, keeping its rows.
CREATE TABLE public.users (
    id         uuid         NOT NULL PRIMARY KEY,
    name       varchar(255) NOT NULL,
    email      varchar(255) NOT NULL CONSTRAINT ukr43af9ap4edm43mmtq01oddj6 UNIQUE,
    password   varchar(255) NOT NULL,
    role       varchar(255) NOT NULL,
    created_at timestamp(6) NOT NULL
);

INSERT INTO public.users (id, name, email, password, role, created_at)
VALUES ('11111111-1111-1111-1111-111111111111', 'Existing', 'existing@example.com',
        '$2a$10$abcdefghijklmnopqrstuuJ8m2o1vJcXSZl6dTgXJjNnBf0nV5W6y', 'USER', now());
