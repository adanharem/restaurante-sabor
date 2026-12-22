package com.adanharem.restaurante.selenium;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acciones de la página que envían de vuelta un identificador al servidor.
 *
 * <p>Todas estaban rotas: CockroachDB genera los identificadores con
 * {@code unique_rowid()}, valores de 19 cifras que superan el entero exacto más
 * grande de JavaScript (9 007 199 254 740 991). Al recibirlos como número,
 * {@code JSON.parse} los redondeaba y el navegador pedía un registro
 * inexistente, así que cada acción terminaba en 404.
 *
 * <p>Se ejecutan desde el propio navegador, con las mismas funciones que usan
 * los botones de la página, para que la prueba falle si alguien vuelve a
 * convertir un identificador con {@code Number()}.
 */
@DisplayName("Acciones del navegador que devuelven un identificador")
class AccionesNavegadorTest extends BaseSeleniumTest {

    /** Ejecuta JavaScript asíncrono y devuelve el texto que produce. */
    private String js(String guion, Object... args) {
        return String.valueOf(((JavascriptExecutor) driver).executeScript(guion, args));
    }

    @Test
    @DisplayName("El identificador de una mesa llega al navegador sin alterarse")
    void identificadorIntacto() {
        driver.get(BASE_URL + "/reservas");
        esperarNuevaPagina();

        String resultado = js("""
            const mesas = await (await fetch('/api/mesas')).json();
            const m = mesas[0];
            // Debe ser texto: como número, JavaScript no puede representarlo exacto.
            return JSON.stringify({tipo: typeof m.id, id: String(m.id)});
            """);

        assertTrue(resultado.contains("\"tipo\":\"string\""),
            "El identificador debe viajar como texto para no perder cifras: " + resultado);
    }

    @Test
    @DisplayName("El personal cambia el estado de una mesa")
    void cambiarEstadoDeMesa() {
        iniciarSesionComoAdmin();
        driver.get(BASE_URL + "/reservas");
        esperarNuevaPagina();

        String resultado = js("""
            const mesas = await (await fetch('/api/mesas')).json();
            const id = mesas[0].id;
            const res = await apiFetch(`/api/mesas/${encodeURIComponent(id)}/estado?estado=OCUPADA`,
                                       {method: 'PUT'});
            return String(res.status);
            """);
        assertEquals("200", resultado, "Marcar una mesa como ocupada debería funcionar.");

        // Se devuelve a su estado original para no dejar el salón alterado.
        js("""
            const mesas = await (await fetch('/api/mesas')).json();
            const id = mesas[0].id;
            await apiFetch(`/api/mesas/${encodeURIComponent(id)}/estado?estado=DISPONIBLE`,
                           {method: 'PUT'});
            return 'ok';
            """);
    }

    @Test
    @DisplayName("Un cliente con sesión reserva una mesa desde la web")
    void reservarMesaDesdeLaWeb() {
        iniciarSesionComoAdmin();
        driver.get(BASE_URL + "/reservas");
        esperarNuevaPagina();

        String resultado = js("""
            const mesas = await (await fetch('/api/mesas')).json();
            const libre = mesas.find(m => m.estado === 'DISPONIBLE');
            if (!libre) return 'sin-mesas-libres';
            const res = await apiFetch(`/api/mesas/${encodeURIComponent(libre.id)}/reservar`,
                                       {method: 'POST'});
            const cuerpo = res.ok ? await res.json() : null;
            const salida = String(res.status) + '|' + (cuerpo ? cuerpo.reservadaPor : '');
            // Se libera de nuevo.
            if (res.ok) {
                await apiFetch(`/api/mesas/${encodeURIComponent(libre.id)}/estado?estado=DISPONIBLE`,
                               {method: 'PUT'});
            }
            return salida;
            """);

        assertTrue(resultado.startsWith("200|admin"),
            "La reserva desde la web debería completarse a nombre del usuario: " + resultado);
    }

    @Test
    @DisplayName("El tablero mueve un pedido de estado")
    void cambiarEstadoDePedido() {
        iniciarSesionComoAdmin();
        driver.get(BASE_URL + "/dashboard/pedidos-live");
        esperarNuevaPagina();

        String resultado = js("""
            // Se genera un pedido de prueba para no depender del histórico.
            const creado = await (await apiFetch('/api/pedidos/demo', {method:'POST'})).json();
            const res = await apiFetch(`/api/pedidos/${encodeURIComponent(creado.id)}/estado`, {
                method: 'PUT',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({estado: 'PREPARANDO'})
            });
            const cuerpo = res.ok ? await res.json() : null;
            // Se cancela para que no ensucie los ingresos.
            if (res.ok) {
                await apiFetch(`/api/pedidos/${encodeURIComponent(creado.id)}/estado`, {
                    method: 'PUT',
                    headers: {'Content-Type': 'application/json'},
                    body: JSON.stringify({estado: 'CANCELADO'})
                });
            }
            return String(res.status) + '|' + (cuerpo ? cuerpo.estado : '');
            """);

        assertTrue(resultado.startsWith("200|PREPARANDO"),
            "Pasar un pedido a preparando debería funcionar: " + resultado);
    }

    @Test
    @DisplayName("Administración edita y borra un platillo del menú")
    void editarYBorrarPlatillo() {
        iniciarSesionComoAdmin();
        driver.get(BASE_URL + "/dashboard/productos");
        esperarNuevaPagina();

        String resultado = js("""
            // Alta
            const alta = await apiFetch('/api/productos', {
                method:'POST', headers:{'Content-Type':'application/json'},
                body: JSON.stringify({name:'Platillo de prueba', category:'Pruebas',
                                      price:11.5, image:'assets/pizza.png', unit:'pza'})});
            if (!alta.ok) return 'alta:' + alta.status;
            const creado = await alta.json();

            // Edición con el identificador recibido
            const edicion = await apiFetch(`/api/productos/${encodeURIComponent(creado.id)}`, {
                method:'PUT', headers:{'Content-Type':'application/json'},
                body: JSON.stringify({name:'Platillo editado', category:'Pruebas',
                                      price:12.5, image:'assets/pizza.png', unit:'pza'})});

            // Baja
            const baja = await apiFetch(`/api/productos/${encodeURIComponent(creado.id)}`,
                                        {method:'DELETE'});
            return 'editar:' + edicion.status + '|borrar:' + baja.status;
            """);

        assertEquals("editar:200|borrar:204", resultado,
            "Editar y borrar un platillo deberían funcionar: " + resultado);
    }

    @Test
    @DisplayName("Un invitado completa la compra desde el carrito")
    void comprarDesdeElCarrito() {
        driver.get(BASE_URL + "/menu");
        esperarNuevaPagina();

        String resultado = js("""
            const pagina = await (await fetch('/api/productos?size=2')).json();
            const items = pagina.content.map(p => ({productoId: p.id, cantidad: 2}));
            const res = await apiFetch('/api/pedidos', {
                method:'POST', headers:{'Content-Type':'application/json'},
                body: JSON.stringify({items, cliente:{nombre:'Prueba', apellido:'Carrito',
                    correo:'prueba.carrito@ejemplo.com', telefono:'5512345678',
                    direccion:'Calle de prueba 1'}})});
            const cuerpo = await res.json();
            return String(res.status) + '|' + (res.ok ? cuerpo.total : cuerpo.error);
            """);

        assertTrue(resultado.startsWith("200|"),
            "La compra debería registrarse; el importe lo calcula el servidor: " + resultado);
        // El importe debe ser el real del catálogo, no cero.
        double total = Double.parseDouble(resultado.split("\\|")[1]);
        assertTrue(total > 0, "El pedido debería tener un importe mayor que cero.");
    }

    @Test
    @DisplayName("Un acceso denegado a la API devuelve 403 en JSON, no 405")
    void accesoDenegadoDevuelve403() {
        // Sesión de cliente: no puede tocar el menú.
        driver.get(BASE_URL + "/login");
        driver.findElement(By.id("username")).sendKeys("admin");
        driver.findElement(By.id("password")).sendKeys("admin");
        driver.findElement(By.cssSelector("button.btn-login")).click();
        esperarNuevaPagina();

        // Se fuerza un fallo de CSRF, que es lo que provocaba el 405.
        String resultado = js("""
            const res = await fetch('/api/mesas/1/estado?estado=OCUPADA', {
                method: 'PUT', headers: {'X-Requested-With': 'XMLHttpRequest'}});
            let cuerpo = '';
            try { cuerpo = (await res.text()).slice(0, 80); } catch (e) {}
            return String(res.status) + '|' + cuerpo;
            """);

        assertTrue(resultado.startsWith("403"),
            "Sin token CSRF debería responder 403, no 405 por el reenvío a la página de error: "
                + resultado);
    }
}
