-- Une base par service, dans un seul serveur MySQL (une base n'est jamais partagee entre services).
-- Executé une seule fois, a la premiere creation du volume. L'utilisateur "app" est cree par l'image (MYSQL_USER).
CREATE DATABASE IF NOT EXISTS roadmap_db   CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS legal_db     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS marketing_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS funding_db   CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON roadmap_db.*   TO 'app'@'%';
GRANT ALL PRIVILEGES ON legal_db.*     TO 'app'@'%';
GRANT ALL PRIVILEGES ON marketing_db.* TO 'app'@'%';
GRANT ALL PRIVILEGES ON funding_db.*   TO 'app'@'%';
FLUSH PRIVILEGES;
