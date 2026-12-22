package Los.abarrotes.controller;

import Los.abarrotes.model.Cliente;
import Los.abarrotes.model.Rol;
import Los.abarrotes.service.ClienteService;
import jakarta.validation.Valid;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * CRUD de clientes.
 *
 * <p>Implementa los Pasos 8 y 9 de la actividad (controlador + vista con
 * formulario y tabla) y las funciones del apartado "Proyecto sugerido":
 * alta, edición, borrado, búsqueda por nombre y correo, paginación,
 * validación con Bean Validation y mensajes de éxito y error.
 *
 * <p>Los campos del formulario conservan los nombres exactos del PDF
 * (nombre, apellido, telefono, correo) para que los localizadores
 * {@code By.name(...)} de las pruebas Selenium funcionen sin adaptaciones.
 */
@Controller
@RequestMapping("/dashboard/clientes")
@PreAuthorize("hasRole('" + Rol.ADMIN + "')")
public class ClienteController {

    private static final int TAMANO_PAGINA = 5;

    private final ClienteService clienteService;

    public ClienteController(ClienteService clienteService) {
        this.clienteService = clienteService;
    }

    /**
     * Recorta los espacios de todos los campos de texto antes de validar.
     *
     * <p>Sin esto, un correo pegado con un espacio al final ("juan@x.com ")
     * falla la validación @Email y el usuario no entiende por qué: la limpieza
     * del servicio ocurre después, cuando el formulario ya se rechazó.
     */
    @InitBinder
    public void configurarBinder(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String inicio(@RequestParam(defaultValue = "") String buscar,
                         @RequestParam(defaultValue = "0") int page,
                         Model model) {
        if (!model.containsAttribute("cliente")) {
            model.addAttribute("cliente", new Cliente());
        }
        poblarListado(model, buscar, page);
        return "dashboard-clientes";
    }

    /** Carga un cliente existente en el formulario (Paso 19: "Editar un cliente"). */
    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id,
                         @RequestParam(defaultValue = "") String buscar,
                         @RequestParam(defaultValue = "0") int page,
                         Model model,
                         RedirectAttributes flash) {
        return clienteService.buscarPorId(id)
            .map(cliente -> {
                model.addAttribute("cliente", cliente);
                model.addAttribute("editando", true);
                poblarListado(model, buscar, page);
                return "dashboard-clientes";
            })
            .orElseGet(() -> {
                flash.addFlashAttribute("error", "El cliente solicitado ya no existe.");
                return "redirect:/dashboard/clientes";
            });
    }

    /** Alta y actualización (Paso 8: {@code POST /guardar}). */
    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("cliente") Cliente cliente,
                          BindingResult resultado,
                          @RequestParam(defaultValue = "") String buscar,
                          @RequestParam(defaultValue = "0") int page,
                          Model model,
                          RedirectAttributes flash) {

        if (clienteService.correoDuplicado(cliente.getCorreo(), cliente.getId())) {
            resultado.rejectValue("correo", "correo.duplicado",
                "Ya existe otro cliente registrado con ese correo.");
        }

        if (resultado.hasErrors()) {
            model.addAttribute("editando", cliente.getId() != null);
            poblarListado(model, buscar, page);
            return "dashboard-clientes";
        }

        boolean esAlta = cliente.getId() == null;
        clienteService.guardar(cliente);

        flash.addFlashAttribute("exito", esAlta
            ? "Cliente registrado correctamente."
            : "Cliente actualizado correctamente.");
        return redirigirAlListado(buscar, page);
    }

    /** Baja (Paso 19: "Eliminar un cliente"). */
    @PostMapping("/eliminar/{id}")
    public String eliminar(@PathVariable Long id,
                           @RequestParam(defaultValue = "") String buscar,
                           @RequestParam(defaultValue = "0") int page,
                           RedirectAttributes flash) {
        if (clienteService.buscarPorId(id).isEmpty()) {
            flash.addFlashAttribute("error", "El cliente solicitado ya no existe.");
        } else if (clienteService.tienePedidos(id)) {
            flash.addFlashAttribute("error",
                "No se puede eliminar: el cliente tiene pedidos registrados en el historial.");
        } else if (clienteService.eliminar(id)) {
            flash.addFlashAttribute("exito", "Cliente eliminado correctamente.");
        } else {
            flash.addFlashAttribute("error", "No fue posible eliminar el cliente.");
        }
        return redirigirAlListado(buscar, page);
    }

    private void poblarListado(Model model, String buscar, int page) {
        Page<Cliente> pagina = clienteService.listar(buscar, page, TAMANO_PAGINA);

        // Si se borra el último registro de la página, retrocede en lugar de
        // dejar la tabla vacía con un paginador desincronizado.
        if (pagina.getTotalPages() > 0 && page >= pagina.getTotalPages()) {
            pagina = clienteService.listar(buscar, pagina.getTotalPages() - 1, TAMANO_PAGINA);
        }

        model.addAttribute("clientes", pagina.getContent());
        model.addAttribute("paginaActual", pagina.getNumber());
        model.addAttribute("totalPaginas", pagina.getTotalPages());
        model.addAttribute("totalClientes", pagina.getTotalElements());
        model.addAttribute("buscar", buscar);
    }

    private String redirigirAlListado(String buscar, int page) {
        String destino = "redirect:/dashboard/clientes?page=" + Math.max(page, 0);
        if (buscar != null && !buscar.isBlank()) {
            destino += "&buscar=" + org.springframework.web.util.UriUtils.encodeQueryParam(buscar, java.nio.charset.StandardCharsets.UTF_8);
        }
        return destino;
    }
}
