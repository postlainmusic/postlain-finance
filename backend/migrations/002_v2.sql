-- POSTLAIN Life Backend v2 Additive Migration (backward-compatible with v1 events/accounts/households)
-- Safe to run repeatedly: uses CREATE TABLE/INDEX IF NOT EXISTS and never drops/alters v1 data.

CREATE TABLE IF NOT EXISTS transactions (
  household TEXT NOT NULL,
  lane TEXT NOT NULL,
  id TEXT NOT NULL,
  by_role TEXT NOT NULL,
  date TEXT NOT NULL,
  kind TEXT NOT NULL CHECK(kind IN ('income','expense','transfer')),
  value INTEGER NOT NULL,
  account TEXT NOT NULL,
  to_account TEXT,
  category TEXT NOT NULL,
  note TEXT NOT NULL DEFAULT '',
  source TEXT NOT NULL DEFAULT 'MANUAL',
  ref TEXT,
  principal INTEGER,
  deleted INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (household, lane, id)
);
CREATE INDEX IF NOT EXISTS idx_tx_lookup ON transactions(household, lane, deleted, date DESC);
CREATE INDEX IF NOT EXISTS idx_tx_category ON transactions(household, lane, category, date DESC);

CREATE TABLE IF NOT EXISTS life_items (
  household TEXT NOT NULL,
  lane TEXT NOT NULL,
  id TEXT NOT NULL,
  by_role TEXT NOT NULL,
  kind TEXT NOT NULL,
  domain TEXT NOT NULL DEFAULT '',
  name TEXT NOT NULL,
  value INTEGER NOT NULL DEFAULT 0,
  saved INTEGER NOT NULL DEFAULT 0,
  due TEXT,
  time TEXT NOT NULL DEFAULT '',
  assignee TEXT NOT NULL DEFAULT 'both',
  repeat TEXT NOT NULL DEFAULT 'none',
  remind INTEGER NOT NULL DEFAULT 0,
  rule TEXT NOT NULL DEFAULT 'due',
  attachment TEXT NOT NULL DEFAULT '',
  note TEXT NOT NULL DEFAULT '',
  done INTEGER NOT NULL DEFAULT 0,
  deleted_at INTEGER,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (household, lane, id)
);
CREATE INDEX IF NOT EXISTS idx_life_active ON life_items(household, lane, deleted_at, domain, due);

CREATE TABLE IF NOT EXISTS period_summaries (
  household TEXT NOT NULL,
  period_key TEXT NOT NULL,
  period_type TEXT NOT NULL CHECK(period_type IN ('cycle','month','year')),
  income INTEGER NOT NULL DEFAULT 0,
  spent INTEGER NOT NULL DEFAULT 0,
  saved INTEGER NOT NULL DEFAULT 0,
  balance INTEGER NOT NULL DEFAULT 0,
  free INTEGER NOT NULL DEFAULT 0,
  burn_rate INTEGER NOT NULL DEFAULT 0,
  projected INTEGER NOT NULL DEFAULT 0,
  runway REAL,
  health_score INTEGER,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (household, period_key, period_type)
);

CREATE TABLE IF NOT EXISTS smart_alerts (
  id TEXT PRIMARY KEY,
  household TEXT NOT NULL,
  target_user TEXT NOT NULL,
  domain TEXT NOT NULL,
  severity TEXT NOT NULL CHECK(severity IN ('INFO','NOTICE','WARNING','CRITICAL')),
  score INTEGER NOT NULL,
  title TEXT NOT NULL,
  body TEXT NOT NULL,
  action_payload TEXT NOT NULL DEFAULT '{}',
  status TEXT NOT NULL DEFAULT 'open' CHECK(status IN ('open','done','snoozed','dismissed')),
  fingerprint TEXT NOT NULL,
  snooze_until INTEGER,
  created_at INTEGER NOT NULL,
  expires_at INTEGER,
  UNIQUE(household, target_user, fingerprint)
);
CREATE INDEX IF NOT EXISTS idx_alerts_active ON smart_alerts(household, target_user, status, score DESC);

CREATE TABLE IF NOT EXISTS cycle_checkpoints (
  household TEXT NOT NULL,
  lane TEXT NOT NULL,
  version INTEGER NOT NULL,
  snapshot_json TEXT NOT NULL,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (household, lane)
);

CREATE TABLE IF NOT EXISTS devices (
  uid TEXT NOT NULL REFERENCES users(id),
  device_id TEXT NOT NULL,
  push_token TEXT NOT NULL DEFAULT '',
  platform TEXT NOT NULL DEFAULT 'android',
  app_version TEXT NOT NULL DEFAULT '',
  last_seen INTEGER NOT NULL,
  PRIMARY KEY (uid, device_id)
);

CREATE TABLE IF NOT EXISTS sync_state (
  household TEXT NOT NULL,
  lane TEXT NOT NULL,
  version INTEGER NOT NULL DEFAULT 0,
  projection_version INTEGER NOT NULL DEFAULT 2,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (household, lane)
);
