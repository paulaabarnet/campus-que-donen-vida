CREATE TABLE universities (
    id BIGINT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    abbreviation VARCHAR(16) NOT NULL UNIQUE,
    city VARCHAR(100) NOT NULL,
    student_count INTEGER NOT NULL CHECK (student_count >= 0),
    student_count_estimated BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(16) NOT NULL CHECK (role IN ('STUDENT', 'ADMIN')),
    enabled BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CHECK (email = lower(btrim(email)) AND email !~ '[[:space:]]')
);

CREATE TABLE student_profiles (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    first_name VARCHAR(100) NOT NULL CHECK (length(btrim(first_name)) > 0),
    last_name VARCHAR(100) NOT NULL CHECK (length(btrim(last_name)) > 0),
    university_id BIGINT NOT NULL REFERENCES universities(id)
);

CREATE INDEX student_profiles_university_idx ON student_profiles(university_id);
