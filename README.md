# Restaurante Sabor

[![Pruebas](https://github.com/adanharem/restaurante-sabor/actions/workflows/pruebas.yml/badge.svg)](https://github.com/adanharem/restaurante-sabor/actions/workflows/pruebas.yml)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![CockroachDB 24.1](https://img.shields.io/badge/CockroachDB-24.1-6933FF)

Aplicación web de restaurante con Spring Boot 4, Thymeleaf y **CockroachDB**:
carta en línea, carrito con generación de ticket, reserva de mesas, panel de
administración con tablero de pedidos en tiempo real y CRUD de clientes con
pruebas automatizadas en Selenium.

![Página de inicio](docs/capturas/inicio.png)

## Funciones principales

- **Pedidos en tiempo real:** tablero de cocina sincronizado por WebSocket
  entre todas las pantallas del personal.
- **Importes calculados en el servidor:** el total que envía el navegador se
  ignora, así que el precio no se puede manipular desde el cliente.
- **Acceso por roles:** administrador, mesero, cocinero, cajero y cliente, con
  reglas por ruta y `@PreAuthorize`.
- **Reserva de mesas:** estados disponible, reservada y ocupada.
- **Panel de administración:** ingresos, pedidos por estado, menú, clientes y
  alta de empleados.

## Capturas

| Pedidos en vivo | Panel de administración |
|---|---|
| ![Tablero de pedidos en vivo](docs/capturas/pedidos-en-vivo.png) | ![Panel de administración](docs/capturas/panel.png) |

| Menú | Reserva de mesas |
|---|---|
| ![Menú con carrito](docs/capturas/menu.png) | ![Estado de las mesas](docs/capturas/reservas.png) |

| Carrito de compra | Gestión de clientes |
|---|---|
| ![Carrito de compra](docs/capturas/carrito.png) | ![Gestión de clientes](docs/capturas/clientes.png) |

Los datos que aparecen en las capturas son ficticios.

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

Requisitos: Java 25 y CockroachDB. Maven no hace falta: el proyecto incluye
`mvnw`.

### 1. Levantar CockroachDB

**Opción rápida: un nodo con Docker**

```bash
docker run -d --name cockroach -p 26257:26257 cockroachdb/cockroach:v24.1.0 start-single-node --insecure
docker exec cockroach ./cockroach sql --insecure -e "CREATE DATABASE IF NOT EXISTS restaurante"
```

**Opción completa: cluster de 4 nodos (WSL / Linux)**

```bash
for i in 1 2 3 4; do cockroach start --insecure --store=/root/node$i --listen-addr=localhost:$((26256+i)) --http-addr=localhost:$((8079+i)) --join=localhost:26257,localhost:26258,localhost:26259,localhost:26260 --background; done
```

La primera vez, inicializar el cluster y crear la base de datos:

```bash
cockroach init --insecure --host=localhost:26257
cockroach sql --insecure --host=localhost:26257 -e "CREATE DATABASE IF NOT EXISTS restaurante"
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

El proyecto tiene 63 pruebas automatizadas. Requieren CockroachDB levantado.
GitHub Actions las ejecuta todas en cada cambio que llega a `main`.

### Suite sin navegador (42 pruebas)

```bash
./mvnw test -Dtest='!com/adanharem/restaurante/selenium/*'
```

Cubre conexión a la base de datos, renderizado de todas las vistas, reglas de
autorización por rol, CRUD de clientes y flujo de pedidos. No necesita servidor
ni navegador: usa MockMvc sobre la pila real de Spring MVC.

### Pruebas Selenium (21 pruebas, requieren Chrome)

```bash
./mvnw test -Dtest='com/adanharem/restaurante/selenium/*'
```

Levantan la aplicación en el puerto **8091** (para no chocar con el servidor de
desarrollo en el 8090) y controlan Chrome en modo headless. Para ver el
navegador en acción:

```bash
./mvnw test -Dtest='com/adanharem/restaurante/selenium/*' -Dselenium.headless=false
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

## Estructura

```
src/main/java/com/adanharem/restaurante/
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
