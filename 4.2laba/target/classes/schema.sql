CREATE TABLE IF NOT EXISTS subscriptions (
                                             email           VARCHAR(255) PRIMARY KEY,
    phone           VARCHAR(32),
    owner_name      VARCHAR(255),
    sub_type        VARCHAR(20)  NOT NULL,
    tariff          VARCHAR(20)  NOT NULL,
    plan_name       VARCHAR(255) NOT NULL,
    base_price      DOUBLE       NOT NULL,
    licenses_count  INT          DEFAULT 1,
    balance         DOUBLE       DEFAULT 0
    );

CREATE TABLE IF NOT EXISTS subscription_options (
                                                    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
                                                    email        VARCHAR(255) NOT NULL,
    option_name  VARCHAR(255) NOT NULL,
    option_cost  DOUBLE       NOT NULL,
    CONSTRAINT fk_options_subscription
    FOREIGN KEY (email) REFERENCES subscriptions(email) ON DELETE CASCADE
    );