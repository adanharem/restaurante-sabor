package com.adanharem.restaurante.selenium;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Recorrido básico de la aplicación en un navegador real.
 *
 * <p>Abre la portada, registra un cliente, comprueba el contenido que carga
 * JavaScript y verifica que los distintos localizadores resuelven al mismo
 * elemento.
 */
@DisplayName("Recorrido básico en el navegador")
class SeleniumTest extends BaseSeleniumTest {

    // -----------------------------------------------------------------
    // Abrir la aplicación
    // -----------------------------------------------------------------
    @Test
    @DisplayName("La portada abre y muestra el mensaje principal")
    void abrirPagina() {
        driver.get(BASE_URL);

        assertTrue(driver.getTitle().contains("Restaurante Sabor"),
            "El título debería identificar al restaurante, pero fue: " + driver.getTitle());
        assertTrue(driver.getPageSource().contains("Vive la Experiencia Sabor"),
            "La portada debería mostrar el mensaje principal.");
    }

    // -----------------------------------------------------------------
    // Llenar, guardar y verificar
    // -----------------------------------------------------------------
    @Test
    @DisplayName("Un cliente registrado aparece en el listado")
    void registrarCliente() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        String correo = correoUnico("juan");

        driver.findElement(By.name("nombre")).sendKeys("Juan");
        driver.findElement(By.name("apellido")).sendKeys("Pérez");
        driver.findElement(By.name("telefono")).sendKeys("5512345678");
        driver.findElement(By.name("correo")).sendKeys(correo);

        clicEnGuardar();

        String pagina = driver.getPageSource();
        assertTrue(pagina.contains("Juan"), "La página debería contener el nombre registrado.");
        assertTrue(pagina.contains("Pérez"), "La página debería contener el apellido registrado.");
        assertTrue(pagina.contains(correo), "La página debería contener el correo registrado.");
    }

    // -----------------------------------------------------------------
    // Esperas implícitas
    // -----------------------------------------------------------------
    @Test
    @DisplayName("La espera implícita permite operar sobre contenido cargado por JavaScript")
    void esperasImplicitas() {
        // El menú se rellena por fetch después de pintar el HTML. Sin la espera
        // configurada en @BeforeEach, este findElement fallaría por carrera.
        driver.get(BASE_URL + "/menu");

        WebElement tarjeta = driver.findElement(By.cssSelector(".product-card .product-name"));

        assertNotNull(tarjeta, "Debería encontrarse al menos un platillo.");
        assertFalse(tarjeta.getText().isBlank(), "El platillo debería mostrar su nombre.");
    }

    // -----------------------------------------------------------------
    // Localizar elementos
    // -----------------------------------------------------------------
    @Test
    @DisplayName("Los distintos localizadores encuentran el mismo campo")
    void localizarElementos() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        // By.id
        assertNotNull(driver.findElement(By.id("correo")));

        // By.name
        assertNotNull(driver.findElement(By.name("nombre")));

        // By.className
        assertNotNull(driver.findElement(By.className("btn-confirm")));

        // By.tagName
        assertFalse(driver.findElements(By.tagName("button")).isEmpty());

        // By.cssSelector
        assertNotNull(driver.findElement(By.cssSelector("#correo")));

        // By.xpath
        assertNotNull(driver.findElement(By.xpath("//input[@name='correo']")));

        // Estos localizadores deben resolver al mismo campo de correo.
        List<By> localizadores = List.of(
            By.id("correo"),
            By.name("correo"),
            By.cssSelector("#correo"),
            By.xpath("//input[@name='correo']")
        );
        String referencia = driver.findElement(By.id("correo")).getAttribute("id");
        for (By localizador : localizadores) {
            assertEquals(referencia, driver.findElement(localizador).getAttribute("id"),
                "El localizador " + localizador + " debería apuntar al mismo campo.");
        }
    }
}
