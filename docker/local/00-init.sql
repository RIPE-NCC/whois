CREATE DATABASE WHOIS_LOCAL;
CREATE DATABASE MAILUPDATES_LOCAL;
CREATE DATABASE ACL_LOCAL;
CREATE DATABASE INTERNALS_LOCAL;
CREATE DATABASE NRTM_LOCAL;
CREATE DATABASE NRTM_CLIENT_LOCAL;
CREATE DATABASE VERSIONS_LOCAL;

CREATE USER 'dbint'@'%';
GRANT ALL PRIVILEGES ON *.* TO 'dbint'@'%';

USE WHOIS_LOCAL;
SOURCE /sql-scripts/whois_schema.sql;
SOURCE /sql-scripts/whois_data.sql;

USE MAILUPDATES_LOCAL;
SOURCE /sql-scripts/mailupdates_schema.sql;

USE ACL_LOCAL;
SOURCE /sql-scripts/acl_schema.sql;

USE INTERNALS_LOCAL;
SOURCE /sql-scripts/internals_schema.sql;
SOURCE /sql-scripts/internals_data.sql;

USE NRTM_LOCAL;
SOURCE /sql-scripts/nrtm_schema.sql;
SOURCE /sql-scripts/nrtm_data.sql;

USE NRTM_CLIENT_LOCAL;
SOURCE /sql-scripts/nrtm_client_schema.sql;
SOURCE /sql-scripts/nrtm_client_data.sql;

USE VERSIONS_LOCAL;
SOURCE /sql-scripts/versions_schema.sql;
SOURCE /sql-scripts/versions_data.sql;
