# CLAUDE.md: resource-service

Las reglas de negocio, historias, arquitectura y convenciones de todo el sistema están en el repo hermano `project-docs`: lee su `CLAUDE.md` primero y trabaja una historia por rama y PR (flujo y definición de hecho allí).

Lo propio de este repo:
- No valida JWT: confía en `X-User-Id` y `X-User-Role` que pone el gateway (RN-AUTH-10) y comprueba el rol él mismo (sin identidad 401, rol insuficiente 403).
- El nombre de un espacio es único **sin distinguir mayúsculas**: lo garantiza un índice único con collation de fuerza 2 en MongoDB, y la carrera entre dos altas iguales se resuelve con `DuplicateKeyException` → 409.
- Los espacios no se borran: se desactivan (`INACTIVE`) y un espacio inactivo es 404 para todos.
- Las claves de los filtros `attr.<clave>` se validan (`^[A-Za-z0-9_-]{1,50}$`): nunca se arma una consulta de Mongo con texto del cliente.
- `mvn test` para pruebas; `mvn verify` en CI (Testcontainers necesita Docker).
