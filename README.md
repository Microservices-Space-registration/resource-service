# resource-service

Catálogo de espacios del sistema de reservas: alta, edición, desactivación, búsqueda y detalle. Los espacios se guardan en **MongoDB** (atributos libres según el tipo de espacio) y nunca se borran: se desactivan.

- Stack: Java 17, Spring Boot 3.3, MongoDB, springdoc-openapi.
- Documentación, historias y reglas de negocio: [project-docs](https://github.com/Microservices-Space-registration/project-docs) (reglas `RN-RES-*`).
- Historias: [US-RES-01](https://github.com/Microservices-Space-registration/resource-service/issues/1), [US-RES-02](https://github.com/Microservices-Space-registration/resource-service/issues/2), [US-RES-03](https://github.com/Microservices-Space-registration/resource-service/issues/3), [US-RES-04](https://github.com/Microservices-Space-registration/resource-service/issues/4), [US-RES-05](https://github.com/Microservices-Space-registration/resource-service/issues/5).

## API (puerto 8082)
El gateway quita el prefijo `/api`: el navegador llama `/api/resources/...` y el servicio recibe `/resources/...`. La documentación interactiva está en `/swagger-ui.html` y `/v3/api-docs`.

| Método y ruta | Quién | Historia |
|---|---|---|
| `POST /resources/spaces` | ADMIN | US-RES-01 crear |

Toda ruta de `/resources/**` exige la identidad que pone el gateway: `X-User-Id` (UUID) y `X-User-Role` (`USER` o `ADMIN`). Sin identidad responde 401; con un rol insuficiente, 403. Los errores son `application/problem+json`.

## Configuración (variables de entorno)
| Variable | Valor por defecto | Uso |
|---|---|---|
| `RESOURCE_DB_URI` | `mongodb://mongo:27017/resourcedb` | URI completa de MongoDB, con usuario y clave (`mongodb://resource:<clave>@mongo:27017/resourcedb?authSource=resourcedb`) |

El usuario de MongoDB solo necesita `readWrite` sobre `resourcedb`: el servicio crea sus índices al arrancar (`auto-index-creation`).

## Pruebas
`mvn test` ejecuta las pruebas; `mvn verify` añade la compuerta de cobertura (80 % de líneas, 70 % de ramas). Las de integración levantan un MongoDB real con Testcontainers, así que necesitan Docker.
