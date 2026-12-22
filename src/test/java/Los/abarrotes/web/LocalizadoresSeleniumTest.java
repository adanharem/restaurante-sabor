package Los.abarrotes.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrato entre las plantillas y las pruebas Selenium.
 *
 * <p>Las pruebas de {@code Los.abarrotes.selenium} necesitan un navegador real.
 * Esta clase comprueba, sin navegador, que cada localizador que utilizan existe
 * de verdad en el HTML que sirve la aplicación: si alguien renombra un id o una
 * clase, el fallo aparece aquí de inmediato en lugar de manifestarse como un
 * NoSuchElementException opaco durante la ejecución de Selenium.
 */
@DisplayName("Localizadores usados por las pruebas Selenium")
class LocalizadoresSeleniumTest extends BaseWebTest {

    @Test
    @WithAnonymousUser
    @DisplayName("Login: #username, #password y button.btn-login")
    void localizadoresDeLogin() throws Exception {
        mockMvc.perform(get("/login"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("id=\"username\"")))
            .andExpect(content().string(containsString("id=\"password\"")))
            .andExpect(content().string(containsString("class=\"btn-login\"")));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("Gestión de clientes: campos del Paso 9 y controles del listado")
    void localizadoresDelCrud() throws Exception {
        var html = mockMvc.perform(get("/dashboard/clientes"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        // Paso 9 / Paso 14: nombres de campo exactos del PDF.
        for (String campo : new String[]{ "nombre", "apellido", "telefono", "correo" }) {
            org.junit.jupiter.api.Assertions.assertTrue(
                html.contains("name=\"" + campo + "\""),
                "Falta el campo name=\"" + campo + "\" que localiza By.name(\"" + campo + "\").");
            org.junit.jupiter.api.Assertions.assertTrue(
                html.contains("id=\"" + campo + "\""),
                "Falta el id=\"" + campo + "\" que localiza By.id(\"" + campo + "\").");
        }

        // Paso 15: el formulario y su único botón Guardar.
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("id=\"cliente-form\""),
            "Falta el formulario #cliente-form.");
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("id=\"btn-guardar\""),
            "Falta el botón #btn-guardar.");

        // El formulario debe contener exactamente un <button> para que
        // By.tagName("button") acotado a él no sea ambiguo.
        int inicio = html.indexOf("id=\"cliente-form\"");
        int fin = html.indexOf("</form>", inicio);
        long botones = html.substring(inicio, fin).split("<button", -1).length - 1;
        org.junit.jupiter.api.Assertions.assertEquals(1, botones,
            "El formulario debe tener un único <button>; encontrados: " + botones);

        // Paso 19: búsqueda, tabla y paginación.
        for (String id : new String[]{ "buscar", "btn-buscar", "tabla-clientes", "form-busqueda" }) {
            org.junit.jupiter.api.Assertions.assertTrue(html.contains("id=\"" + id + "\""),
                "Falta el elemento #" + id + ".");
        }
    }

    @Test
    @WithMockUser(username = "cliente", roles = "USER")
    @DisplayName("Cierre de sesión: .logout-form button")
    void localizadorDeLogout() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("class=\"logout-form\"")));
    }

    @Test
    @WithAnonymousUser
    @DisplayName("Menú: contenedor que rellena JavaScript y buscador")
    void localizadoresDelMenu() throws Exception {
        mockMvc.perform(get("/menu"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("id=\"products-grid\"")))
            .andExpect(content().string(containsString("id=\"menuSearchInput\"")));
    }

    @Test
    @WithAnonymousUser
    @DisplayName("Portada: título y titular que verifica el Paso 13")
    void localizadoresDeLaPortada() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Restaurante Sabor")))
            .andExpect(content().string(containsString("Vive la Experiencia Sabor")));
    }
}
