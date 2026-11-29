CREATE TABLE metadata (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL);
CREATE TABLE groups (position INTEGER PRIMARY KEY, label TEXT NOT NULL UNIQUE);
CREATE TABLE departments (group_position INTEGER NOT NULL REFERENCES groups(position), position INTEGER NOT NULL, label TEXT NOT NULL, PRIMARY KEY(group_position, position), UNIQUE(group_position, label));
