CREATE TABLE IF NOT EXISTS accounts(
 login TEXT PRIMARY KEY CHECK(login IN ('husband','wife')),
 uid TEXT NOT NULL UNIQUE REFERENCES users(id),
 activation TEXT UNIQUE, salt TEXT, verifier TEXT, generation INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS sessions(
 digest TEXT PRIMARY KEY, uid TEXT NOT NULL REFERENCES users(id),
 generation INTEGER NOT NULL, expires INTEGER NOT NULL
);
INSERT OR IGNORE INTO users VALUES('finance-A',hex(randomblob(32)),unixepoch()*1000);
INSERT OR IGNORE INTO users VALUES('finance-B',hex(randomblob(32)),unixepoch()*1000);
INSERT OR IGNORE INTO households(id,a,b) VALUES('finance-home','finance-A','finance-B');
INSERT OR IGNORE INTO accounts(login,uid) VALUES('husband','finance-A'),('wife','finance-B');
