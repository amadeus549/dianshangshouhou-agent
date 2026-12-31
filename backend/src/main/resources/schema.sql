CREATE TABLE IF NOT EXISTS shop_order (
  id VARCHAR(30) PRIMARY KEY, customer VARCHAR(40) NOT NULL, product VARCHAR(100) NOT NULL,
  amount DECIMAL(10,2) NOT NULL, delivered DATE, logistics VARCHAR(100) NOT NULL
);
CREATE TABLE IF NOT EXISTS policy (
  id VARCHAR(20) PRIMARY KEY, category VARCHAR(20) NOT NULL, title VARCHAR(100) NOT NULL,
  keywords VARCHAR(200) NOT NULL, body VARCHAR(2000) NOT NULL
);
CREATE TABLE IF NOT EXISTS ticket (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id VARCHAR(30) NOT NULL, title VARCHAR(100) NOT NULL,
  detail VARCHAR(2000) NOT NULL, category VARCHAR(20) NOT NULL, priority VARCHAR(12) NOT NULL,
  status VARCHAR(20) NOT NULL, version INT NOT NULL DEFAULT 0,
  created TIMESTAMP NOT NULL, updated TIMESTAMP NOT NULL, analysis LONGTEXT,
  FOREIGN KEY (order_id) REFERENCES shop_order(id),
  KEY ix_ticket_history (order_id,status,updated)
);
CREATE TABLE IF NOT EXISTS ticket_event (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, ticket_id BIGINT NOT NULL,
  actor VARCHAR(20) NOT NULL, action VARCHAR(40) NOT NULL, note VARCHAR(2000) NOT NULL,
  occurred TIMESTAMP NOT NULL,
  FOREIGN KEY (ticket_id) REFERENCES ticket(id),
  KEY ix_event_ticket(ticket_id,id)
);
CREATE TABLE IF NOT EXISTS app_user (
  username VARCHAR(40) PRIMARY KEY, password_hash VARCHAR(100) NOT NULL, app_role VARCHAR(16) NOT NULL
);
CREATE TABLE IF NOT EXISTS ticket_policy_turn (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, ticket_id BIGINT NOT NULL,
  author VARCHAR(40) NOT NULL, question VARCHAR(500) NOT NULL, answer VARCHAR(2000) NOT NULL,
  retrieval VARCHAR(12) NOT NULL, citations_json LONGTEXT NOT NULL, created TIMESTAMP NOT NULL,
  FOREIGN KEY (ticket_id) REFERENCES ticket(id),
  KEY ix_policy_turn_ticket (ticket_id,id)
);
