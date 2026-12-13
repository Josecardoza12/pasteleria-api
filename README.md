# pasteleria-api

API REST de Pastelería Mil Sabores (DSY1104 Desarrollo Fullstack II).

Spring Boot 4.1 · Java 21 · MySQL · Spring Security + JWT · Swagger (springdoc)

## Requisitos

- Java 21 (IntelliJ IDEA con Maven en "Bundled (Maven 3)")
- MySQL en `localhost:3306` (Laragon o XAMPP)

## Configuración

La API lee los datos sensibles desde **variables de entorno**. Ningún valor real se guarda en el repositorio.

| Variable | Obligatoria | Para qué sirve | Valor por defecto |
|---|---|---|---|
| `JWT_SECRET` | Sí | Clave con que se firman los tokens JWT. Mínimo 32 caracteres. | No tiene: sin ella la API no arranca |
| `DB_USER` | No | Usuario de MySQL | `root` |
| `DB_PASSWORD` | No | Contraseña de MySQL | vacía |

### 1. Generar una clave JWT propia

Cada integrante genera su propia clave. No se comparte, no se envía por chat y no se sube a GitHub.

En PowerShell:

```powershell
$b = New-Object byte[] 48; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

El resultado es un texto aleatorio de 64 caracteres.

### 2. Configurarla en IntelliJ

1. Selector de ejecución (arriba, junto a Play) → **Edit Configurations...**
2. Crear o elegir la configuración **Application** de `PasteleriaApiApplication`.
3. En **Environment variables** escribir: `JWT_SECRET=<clave generada>`
   (si MySQL tiene contraseña: `JWT_SECRET=<clave>;DB_PASSWORD=<contraseña>`).
4. Dejar **sin marcar** "Store as project file", para que la clave no quede en un archivo del proyecto.

Alternativa: crearla como variable de usuario de Windows ("Editar las variables de entorno del sistema") y reiniciar IntelliJ.

### Si falta la clave

La API no arranca y muestra:

```
Falta la clave JWT. Define la variable de entorno JWT_SECRET (mínimo 32 caracteres) antes de iniciar la API.
```

### Rotación de la clave

Cambiar `JWT_SECRET` invalida todos los tokens emitidos con la clave anterior: los usuarios con sesión abierta deben iniciar sesión de nuevo. La clave de desarrollo que estuvo publicada en versiones anteriores del repositorio ya no se usa en ningún entorno.

## Cómo levantar la API

1. Encender MySQL en Laragon o XAMPP.
2. Configurar `JWT_SECRET` (sección anterior).
3. Ejecutar `PasteleriaApiApplication` en IntelliJ.
4. La base `pasteleria_db` y sus tablas se crean solas al arrancar.

| Recurso | URL |
|---|---|
| API | http://localhost:8080/api/v1 |
| Swagger | http://localhost:8080/swagger-ui.html |

## Pruebas

```
.\mvnw.cmd test
```

Las pruebas usan H2 en memoria y una clave JWT exclusiva de pruebas (`src/test/resources/application.properties`), así que no necesitan MySQL encendido ni la variable `JWT_SECRET`.

## Estructura

Paquete base: `com.pasteleriamilsabores.pasteleria.api`

| Paquete | Contenido |
|---|---|
| model | Entidades JPA (cada @Entity es una tabla) |
| repository | Repositorios JpaRepository |
| dto | Objetos que entran y salen como JSON |
| service | Lógica de negocio |
| controller | Controladores REST bajo /api/v1 |
| security | Spring Security, JWT y roles |
| exception | Manejo global de errores (ErrorApi) |
| config | Swagger y datos iniciales |

## Equipo

- José Cardoza Miranda
- Juan Núñez Sánchez
- Catalina Díaz Moraga