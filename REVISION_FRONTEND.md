# Revisión del frontend

Se revisaron las vistas JSF de inicio de sesión y reservas en la rama `feature/joel-cori`.

| Vista | Hallazgo | Cambio propuesto |
| --- | --- | --- |
| `src/main/webapp/login.xhtml` | Las etiquetas HTML apuntan a `username` y `password`. JSF genera identificadores de cliente con el prefijo de `formLogin`. | Usar `h:outputLabel` para que JSF resuelva el identificador de cada campo. |
| `src/main/webapp/reservas.xhtml` | Las etiquetas de entrada y salida, número de huéspedes y servicios extra carecen de una asociación con sus campos. | Asignar un `id` a cada campo y enlazarlo mediante `h:outputLabel`. |

La revisión se hizo sobre el código fuente. Para verificar una corrección en el navegador, pulsar cada etiqueta y comprobar que el foco pasa al campo correspondiente.
