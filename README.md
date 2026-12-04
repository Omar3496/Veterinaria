# Sirbull Pet Clinic (`Veterinaria`)

Sistema integral de gestión veterinaria compuesto por:

- **Backend (`Veterinaria/`)**: API REST en **Spring Boot 4.1 / Java 25** con Spring Security (JWT + RBAC), Spring Data JPA, base de datos local **H2** persistente en archivo y documentación OpenAPI / Swagger.
- **Frontend (`frontend/`)**: Aplicación web en **React 19 + Vite 8 + TailwindCSS 4** con landing pública, tienda, portal del cliente y panel administrativo / clínico.

---

## 1. Requisitos previos

Asegúrate de tener instalado:

- **Java JDK 25** (por ejemplo, Eclipse Temurin 25 o Microsoft Build of OpenJDK 25).
  ```powershell
  java -version
  ```
- **Node.js `20.19+` o `22.12+` (LTS)** y **npm**.
  ```powershell
  node -v
  npm -v
  ```

> **No es necesario instalar Maven ni un motor de base de datos externo.** El proyecto incluye Maven Wrapper (`mvnw.cmd` / `./mvnw`) y utiliza una base de datos **H2** local que se crea automáticamente en `Veterinaria/data/idat_proyecto_db.mv.db` con datos de prueba precargados al primer arranque (`DataSeeder`).

---

## 2. Configurar variables de entorno (`.env`)

El backend requiere una clave `SECRET_KEY` para firmar los tokens JWT (mínimo 32 caracteres y 8 caracteres distintos). Como el archivo `.env` no se sube al repositorio, créalo en la **raíz del proyecto** copiando `.env.example`:

- **Windows (PowerShell):**
  ```powershell
  Copy-Item .env.example .env
  ```
- **Windows (CMD):**
  ```cmd
  copy .env.example .env
  ```
- **macOS / Linux:**
  ```bash
  cp .env.example .env
  ```

> Con los valores incluidos en `.env.example` el sistema ya puede ejecutarse localmente de inmediato. Las credenciales de Google (`GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET`) son **opcionales** y solo se necesitan si se desea probar el botón *"Iniciar sesión con Google"*.

---

## 3. Levantar el Backend (puerto `8081`)

Abre una **primera terminal** en la raíz del proyecto y ejecuta:

- **Windows (PowerShell / CMD):**
  ```powershell
  cd Veterinaria
  .\mvnw.cmd spring-boot:run
  ```
- **macOS / Linux:**
  ```bash
  cd Veterinaria
  ./mvnw spring-boot:run
  ```

La primera ejecución descargará las dependencias de Maven y puede tardar 1–2 minutos. Cuando aparezca en consola **`Started VeterinariaApplication`**, el backend estará listo y habrá cargado automáticamente los usuarios, clientes, mascotas, citas, exámenes auxiliares y 49 productos de prueba.

### Verificar que el backend está activo

| Recurso | URL | Resultado esperado |
| :--- | :--- | :--- |
| Estado del API | `http://localhost:8081/` | `{"message":"Sirbull Pet API - Online"}` |
| Swagger UI (OpenAPI) | `http://localhost:8081/swagger-ui.html` | Documentación interactiva con autenticación Bearer JWT |
| Dashboard de puntos críticos (`@Query`) | `http://localhost:8081/dashboard` | Reporte en texto plano de mascotas y medicamentos críticos |

*(Deja esta terminal abierta mientras usas el sistema.)*

---

## 4. Levantar el Frontend (puerto `5173`)

Abre una **segunda terminal** en la raíz del proyecto y ejecuta:

```powershell
cd frontend
npm install
npm run dev
```

Cuando Vite muestre la URL local, abre en el navegador:

**`http://localhost:5173`**

> Vite ya cuenta con proxy configurado hacia `http://localhost:8081` para las rutas `/api` y `/token`, por lo que el frontend se conecta automáticamente al backend sin configuración adicional.

---

## 5. Probar el sistema

### Usuarios de prueba precargados

Al iniciar el backend por primera vez, `DataSeeder` registra los siguientes usuarios:

| Rol | Usuario | Contraseña | Vistas principales |
| :--- | :--- | :--- | :--- |
| `Administrador` | `admin` | `admin123` | Acceso total: `/dashboard`, `/clientes`, `/citas`, `/historial`, `/examenes-auxiliares`, `/inventario`, `/ventas`, `/reportes`, `/auditoria`, `/usuarios` |
| `Veterinario` | `vet` | `vet123` | Panel clínico: `/dashboard`, `/clientes`, `/citas`, `/historial`, `/examenes-auxiliares`, `/inventario`, `/ventas` |
| `Recepcionista` | `recep` | `recep123` | Panel operativo: `/dashboard`, `/clientes`, `/citas`, `/historial`, `/examenes-auxiliares`, `/inventario`, `/ventas`, `/reportes` |
| `Cliente` | `jperez` | `cliente123` | Portal del cliente (`/portal`): mascotas **Firulais**, **Michi**, **Toby** y sus citas |
| `Cliente` | `mlopez` | `cliente123` | Portal del cliente (`/portal`): mascotas **Rex**, **Luna** y sus citas |

### Recorrido sugerido

1. **Sitio público**: ingresa a `http://localhost:5173` para ver la landing y explorar el catálogo público en `/tienda`.
2. **Panel administrativo**: ve a `http://localhost:5173/login` e inicia sesión con `admin` / `admin123` (vienen precargados en el formulario) para probar clientes, mascotas, citas, historial clínico, exámenes auxiliares, inventario, ventas/POS, reportes, auditoría y gestión de usuarios.
3. **Portal del cliente y control de roles**: cierra sesión e inicia sesión con `jperez` / `cliente123` para probar `/portal` y verificar el aislamiento por rol.
4. **Pruebas directas del API**: usa **Swagger UI** (`http://localhost:8081/swagger-ui.html`), el **Dashboard de consultas críticas** (`http://localhost:8081/dashboard`) o la colección de **Bruno** documentada en [`bruno/README.md`](bruno/README.md).

---

## 6. Comandos útiles

- **Ejecutar pruebas automatizadas del backend** (usa una base H2 en memoria aislada, sin afectar tus datos locales):
  ```powershell
  cd Veterinaria
  .\mvnw.cmd test
  ```
- **Reiniciar la base de datos de prueba desde cero**: detén el backend (`Ctrl + C`), elimina la carpeta `Veterinaria/data/` y vuelve a ejecutar `.\mvnw.cmd spring-boot:run`.
- **Script SQL de referencia** (esquema de 28 tablas + datos demo): [`database/sirbull_veterinaria.sql`](database/sirbull_veterinaria.sql).

---

## 7. Solución rápida de problemas

- **Error `JWT secret key (jwt.secret or SECRET_KEY) must be configured`**: falta el archivo `.env` en la raíz del proyecto o `SECRET_KEY` tiene menos de 32 caracteres. Repite el **Paso 2**.
- **Error de versión de Java (`release version 25 not supported`)**: verifica `java -version`. Si tienes otra versión instalada por defecto (p. ej. JDK 17 o 21), configura `JAVA_HOME` apuntando al directorio de **JDK 25** antes de ejecutar `mvnw`.
- **PowerShell bloquea `npm` (`running scripts is disabled`)**: ejecuta `npm.cmd install` y `npm.cmd run dev`, usa Símbolo del sistema (CMD), o habilita scripts para tu usuario con:
  ```powershell
  Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
  ```
- **Puerto `8081` o `5173` ocupado**: cierra la aplicación o terminal que esté utilizando ese puerto y vuelve a iniciar el servicio.
