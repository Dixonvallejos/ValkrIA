# ValkirIA

Interfaz web interna para conversar con Ollama usando autenticacion Microsoft Entra ID, Oracle Database para historial y soporte de documentos/carpetas.

## Componentes

- Java 21
- Spring Boot 3.5
- Microsoft Entra ID via OAuth2/OIDC
- Oracle Database 23ai
- Ollama remoto
- Thymeleaf, HTML, CSS y JavaScript

## Variables requeridas

Configurar en el entorno o en un archivo externo como `/etc/valkiria.env`:

```bash
ENTRA_CLIENT_ID=
ENTRA_TENANT_ID=
ENTRA_CLIENT_SECRET=
ENTRA_REDIRECT_URI=
ENTRA_POST_LOGOUT_REDIRECT_URI=

ORACLE_JDBC_URL=
ORACLE_USERNAME=
ORACLE_PASSWORD=

OLLAMA_URL=
OLLAMA_MODEL=
JPA_DDL_AUTO=update
```

No subir secretos reales al repositorio.

## Ejecucion local

```bash
cd backend
mvn spring-boot:run
```

## Produccion

La aplicacion esta pensada para correr en Linux detras de Nginx HTTPS y con Oracle/Ollama configurados por variables de entorno.
