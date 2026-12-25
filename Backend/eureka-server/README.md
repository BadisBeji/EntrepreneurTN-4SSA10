# eureka-server

Annuaire des services (Eureka, port **8761**) : chaque microservice s'y enregistre (`spring.application.name`), la Gateway (`lb://`) et OpenFeign y retrouvent les adresses. Même configuration que l'atelier Eureka (le serveur ne s'enregistre pas lui-même).

Lancer : `mvn spring-boot:run`, puis http://localhost:8761.

État : fonctionne (tableau de bord sur http://localhost:8761).
