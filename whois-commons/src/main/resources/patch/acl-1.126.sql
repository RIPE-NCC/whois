ALTER TABLE `override_users`
    MODIFY COLUMN `password` varchar(64) DEFAULT NULL;

TRUNCATE version;
INSERT INTO version VALUES ('whois-1.126');