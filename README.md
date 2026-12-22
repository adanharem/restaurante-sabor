# Restaurante Sabor

Aplicación web de restaurante con Spring Boot 4, Thymeleaf y **CockroachDB**:
carta en línea, carrito con generación de ticket, reserva de mesas, panel de
administración con tablero de pedidos en tiempo real y CRUD de clientes con
pruebas automatizadas en Selenium.

---

## Stack

| Capa | Tecnología |
|---|---|
| Backend | Spring Boot 4.1 · Java 25 |
| Vistas | Thymeleaf + Spring Security Extras |
| Seguridad | Spring Security 7 (BCrypt, CSRF por cookie, roles) |
| Persistencia | Spring Data JPA + Hibernate 7 (`CockroachDialect`) |
| Base de datos | CockroachDB v24.1 — cluster local de 4 nodos |
| Tiempo real | WebSocket + STOMP sobre SockJS |
| Pruebas | JUnit 5 · MockMvc · Selenium 4.34 · WebDriverManager 6.1 |

> CockroachDB habla el protocolo de PostgreSQL, por eso el driver JDBC es
> `org.postgresql`. No es una base de datos PostgreSQL.

---

## Puesta en marcha

### 1. Levantar el cluster de CockroachDB (WSL / Linux)

```bash
for i in 1 2 3 4; do cockroach start --insecure --store=/root/node$i --listen-addr=localhost:$((26256+i)) --http-addr=localhost:$((8079+i)) --join=localhost:26257,localhost:26258,localhost:26259,localhost:26260 --background; done
```

Comprobar que los cuatro nodos están vivos:

```bash
cockroach node status --insecure --host=localhost:26257
```

### 2. Arrancar la aplicación

```bash
./mvnw spring-boot:run
```

La app queda en **http://localhost:8090**
(el 8080 lo ocupa la consola web del nodo 1 de CockroachDB).

### 3. Acceder

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin` | ADMIN |

El administrador se crea solo en el primer arranque, junto con 8 mesas y 8
platillos. La siembra es idempotente: no duplica nada al reiniciar.

### 4. Manual de usuario

El sistema incluye su propio manual en **`/dashboard/manual`**, accesible desde
el botón *Manual de Usuario* del panel. Está abierto a todo el personal y cubre
las once áreas de la aplicación (acceso, roles, panel, tablero de pedidos,
salón, clientes, menú, empleados, perfil, recorrido del cliente y resolución de
avisos). Incluye botón de impresión con hoja de estilo propia.

---

## Pruebas

Las 56 pruebas pasan en verde. Requieren el cluster de CockroachDB levantado.

### Suite sin navegador (42 pruebas)

```bash
./mvnw test -Dtest='!Los.abarrotes.selenium.*'
```

Cubre conexión a la base de datos, renderizado de todas las vistas, reglas de
autorización por rol, CRUD de clientes y flujo de pedidos. No necesita servidor
ni navegador: usa MockMvc sobre la pila real de Spring MVC.

### Pruebas Selenium (14 pruebas, requieren Chrome)

```bash
./mvnw test -Dtest='Los.abarrotes.selenium.*'
```

Levantan la aplicación en el puerto **8091** (para no chocar con el servidor de
desarrollo en el 8090) y controlan Chrome en modo headless. Para ver el
navegador en acción:

```bash
./mvnw test -Dtest='Los.abarrotes.selenium.*' -Dselenium.headless=false
```

> Los clics se hacen con el ayudante `clic(...)` de `BaseSeleniumTest`, que
> centra el elemento con `behavior:'instant'`. La hoja de estilos declara
> `html { scroll-behavior: smooth }`, de modo que un desplazamiento animado hace
> que Selenium calcule las coordenadas del clic antes de que termine la
> animación y falle con *element click intercepted*.

### Todo junto

```bash
./mvnw test
```

---

## Mapa de la actividad (PDF) → código

| Paso | Dónde está |
|---|---|
| 1-4 · Proyecto y configuración | `pom.xml`, `application.properties` |
| 5 · Entidad Cliente | `model/Cliente.java` (nombre, apellido, teléfono, correo) |
| 6 · Repository | `repository/ClienteRepository.java` |
| 7 · Service | `service/ClienteService.java` (`listar()`, `guardar()`) |
| 8 · Controller | `controller/ClienteController.java` |
| 9 · Vista con formulario y tabla | `templates/dashboard-clientes.html` |
| 10 · Selenium en el pom | `pom.xml` (selenium-java 4.34.0, webdrivermanager 6.1.0) |
| 11 · Carpeta de pruebas | `src/test/java/Los/abarrotes/selenium/` |
| 12 · Primera prueba (ciclo del driver) | `selenium/BaseSeleniumTest.java` |
| 13 · Abrir la aplicación | `selenium/SeleniumTest#abrirPagina` |
| 14 · Llenar el formulario | `selenium/SeleniumTest#registrarCliente` |
| 15 · Clic en Guardar | `selenium/SeleniumTest#registrarCliente` |
| 16 · Verificar el resultado | `selenium/SeleniumTest#registrarCliente` |
| 17 · Esperas implícitas | `selenium/BaseSeleniumTest#iniciar` + `SeleniumTest#esperasImplicitas` |
| 18 · Localizar elementos | `selenium/SeleniumTest#localizarElementos` (las 6 estrategias) |
| 19 · Varias pruebas | `selenium/ClienteCrudSeleniumTest` (los 10 escenarios) |

**Proyecto sugerido** — implementado en su totalidad: inicio de sesión con
autenticación, registro/edición/eliminación de clientes, búsqueda por nombre y
correo, paginación, Bean Validation, mensajes de éxito y error, interfaz propia
y pruebas Selenium de todos los casos de uso.

> El PDF plantea MySQL. Este proyecto conserva **CockroachDB**, que es el motor
> con el que ya estaba desarrollado; sólo cambia el driver y el dialecto, la
> lógica de la actividad es idéntica.

---

## Estructura

```
src/main/java/Los/abarrotes/
├── config/       SecurityConfig · CsrfCookieFilter · WebSocketConfig · DataInitializer
├── controller/   Home · Auth · Perfil · Dashboard · Cliente · Producto · Pedido · Mesa · Empleado
├── dto/          NuevoPedidoRequest · PerfilDTO · RegistroForm
├── model/        Usuario · Cliente · Producto · Pedido · Mesa · EstadoMesa · EstadoPedido · Rol
├── repository/   Un JpaRepository por entidad
└── service/      ClienteService · PedidoService · CustomUserDetailsService

src/main/resources/
├── templates/
│   ├── fragments/    layout.html (navbar, carrito, pie) · error-page.html
│   ├── manual.html   manual de usuario del personal
│   └── *.html        páginas públicas y del panel
└── static/           style.css · app.js · favicon.svg · assets/
```

---

## Notas de operación

- **Desfase de reloj en WSL.** CockroachDB rechaza desfases mayores de 500 ms.
  Si al arrancar aparece `remote wall time is too far ahead`, para los nodos,
  espera unos segundos y vuelve a arrancarlos:
  `pkill -x cockroach && sleep 10` y repetir el comando de arranque.
- **Esquema.** `ddl-auto=update` mantiene las tablas al día. La propiedad
  `hibernate.validator.apply_to_ddl=false` evita que las anotaciones `@Size`
  intenten estrechar columnas existentes, algo que CockroachDB sólo admite en
  modo experimental.
