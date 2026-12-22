/* =====================================================================
   Restaurante Sabor — lógica de la tienda
   ===================================================================== */
'use strict';

/*
 * Se cambió la clave al corregir el tratamiento de los identificadores: los
 * carritos guardados antes contienen identificadores redondeados por
 * JavaScript, que ya no corresponden a ningún platillo. Con una clave nueva se
 * descartan solos en lugar de fallar al pagar.
 */
const CART_KEY = 'restaurant_cart_v2';

/**
 * Compara identificadores como texto.
 *
 * Los identificadores de CockroachDB tienen 19 cifras y superan el entero
 * exacto máximo de JavaScript, así que convertirlos con Number() los altera.
 * Se tratan siempre como cadenas opacas: nunca se hacen cuentas con ellos.
 */
function mismoId(a, b) {
    return String(a) === String(b);
}

let products = [];
let cart = cargarCarrito();

/* ---------------------------------------------------------------------
   Utilidades
   ------------------------------------------------------------------ */

/**
 * Escapa texto antes de interpolarlo en innerHTML.
 *
 * Los nombres de producto y de usuario se inyectaban sin filtrar: bastaba con
 * registrarse como <img src=x onerror=...> para ejecutar código en la sesión
 * de quien viera la lista de mesas o el panel.
 */
function esc(valor) {
    if (valor === null || valor === undefined) return '';
    return String(valor)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatCurrency(amount) {
    const numero = Number(amount);
    return new Intl.NumberFormat('es-MX', { style: 'currency', currency: 'MXN' })
        .format(Number.isFinite(numero) ? numero : 0);
}

/** Lee el token CSRF que Spring Security deja en la cookie XSRF-TOKEN. */
function csrfToken() {
    const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
    return match ? decodeURIComponent(match[1]) : null;
}

/** fetch con el token CSRF ya incorporado en los métodos que lo requieren. */
async function apiFetch(url, options = {}) {
    const config = { ...options, headers: { ...(options.headers || {}) } };
    const metodo = (config.method || 'GET').toUpperCase();

    if (!['GET', 'HEAD', 'OPTIONS'].includes(metodo)) {
        const token = csrfToken();
        if (token) config.headers['X-XSRF-TOKEN'] = token;
    }
    config.headers['X-Requested-With'] = 'XMLHttpRequest';
    return fetch(url, config);
}

function toast(texto, tipo = 'info') {
    const colores = {
        exito: '#10b981',
        error: '#ef4444',
        info: '#3b82f6',
        aviso: '#f59e0b'
    };
    if (typeof Toastify !== 'function') {
        console.log(`[${tipo}] ${texto}`);
        return;
    }
    Toastify({
        text: texto,
        duration: tipo === 'error' ? 5000 : 3000,
        close: true,
        gravity: 'bottom',
        position: 'right',
        stopOnFocus: true,
        style: {
            background: colores[tipo] || colores.info,
            borderRadius: '10px',
            fontFamily: "'Outfit', sans-serif",
            boxShadow: '0 8px 20px rgba(15, 23, 42, 0.18)'
        }
    }).showToast();
}

/** Retrasa la ejecución para no lanzar una petición por cada tecla. */
function debounce(fn, espera = 350) {
    let temporizador;
    return function (...args) {
        clearTimeout(temporizador);
        temporizador = setTimeout(() => fn.apply(this, args), espera);
    };
}

function cargarCarrito() {
    try {
        const guardado = JSON.parse(localStorage.getItem(CART_KEY));
        if (!Array.isArray(guardado)) return [];
        // Descarta entradas corruptas de versiones anteriores del carrito. El
        // identificador se normaliza a texto: es una cadena opaca, no un número.
        return guardado
            .filter(item => item && item.id !== undefined && item.id !== null &&
                Number.isFinite(Number(item.price)) && Number(item.quantity) > 0)
            .map(item => ({ ...item, id: String(item.id) }));
    } catch (e) {
        console.warn('Carrito ilegible en localStorage, se reinicia.', e);
        return [];
    }
}

/* ---------------------------------------------------------------------
   Referencias del DOM
   ------------------------------------------------------------------ */
const productsGrid = document.getElementById('products-grid');
const cartIcon = document.getElementById('cart-icon');
const cartCount = document.getElementById('cart-count');
const cartOverlay = document.getElementById('cart-overlay');
const cartSidebar = document.getElementById('cart-sidebar');
const closeCartBtn = document.getElementById('close-cart');
const cartItemsContainer = document.getElementById('cart-items');
const cartTotalPrice = document.getElementById('cart-total-price');
const btnCheckout = document.getElementById('btn-checkout');

const checkoutModal = document.getElementById('checkout-modal');
const closeCheckoutModal = document.getElementById('close-checkout-modal');
const checkoutForm = document.getElementById('checkout-form');
const ticketModal = document.getElementById('ticket-modal');
const btnCloseTicket = document.getElementById('btn-close-ticket');
const ticketBody = document.getElementById('ticket-body');
const btnConfirmOrder = document.getElementById('btn-confirm-order');

/* ---------------------------------------------------------------------
   Menú de navegación (móvil)
   ------------------------------------------------------------------ */
function initNavToggle() {
    const toggle = document.getElementById('nav-toggle');
    const menu = document.getElementById('nav-menu');
    if (!toggle || !menu) return;

    toggle.addEventListener('click', () => {
        const abierto = menu.classList.toggle('open');
        toggle.setAttribute('aria-expanded', String(abierto));
    });

    // Cierra al pulsar fuera o con Escape.
    document.addEventListener('click', (e) => {
        if (!menu.contains(e.target) && !toggle.contains(e.target) && menu.classList.contains('open')) {
            menu.classList.remove('open');
            toggle.setAttribute('aria-expanded', 'false');
        }
    });
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && menu.classList.contains('open')) {
            menu.classList.remove('open');
            toggle.setAttribute('aria-expanded', 'false');
            toggle.focus();
        }
    });
}

/* ---------------------------------------------------------------------
   Catálogo
   ------------------------------------------------------------------ */
let currentMenuPage = 0;
let menuTotalPages = 1;
const menuPageSize = 8;

function mostrarEsqueletos() {
    if (!productsGrid) return;
    productsGrid.innerHTML = Array.from({ length: 4 }, () => `
        <div class="skeleton-card">
            <div class="skeleton-block skeleton-img"></div>
            <div class="skeleton-block skeleton-line"></div>
            <div class="skeleton-block skeleton-line short"></div>
            <div class="skeleton-block skeleton-line"></div>
        </div>
    `).join('');
}

async function fetchProducts() {
    try {
        const searchInput = document.getElementById('menuSearchInput');
        const search = searchInput ? searchInput.value : '';
        const url = `/api/productos?page=${currentMenuPage}&size=${menuPageSize}&search=${encodeURIComponent(search)}`;
        const response = await apiFetch(url);

        if (!response.ok) {
            console.error('No se pudieron cargar los productos. HTTP ' + response.status);
            toast('No se pudo cargar el menú. Inténtalo de nuevo.', 'error');
            return false;
        }

        const pageData = await response.json();
        products = Array.isArray(pageData.content) ? pageData.content : [];
        menuTotalPages = pageData.totalPages || 0;
        if (currentMenuPage > 0 && currentMenuPage >= menuTotalPages) {
            currentMenuPage = Math.max(menuTotalPages - 1, 0);
        }
        actualizarPaginador();
        return true;
    } catch (error) {
        console.error('Error al conectar con la API de productos:', error);
        toast('Sin conexión con el servidor.', 'error');
        return false;
    }
}

function actualizarPaginador() {
    const pageInfo = document.getElementById('menu-page-info');
    if (!pageInfo) return;
    pageInfo.textContent = `Página ${menuTotalPages === 0 ? 0 : currentMenuPage + 1} de ${menuTotalPages || 0}`;

    const prev = document.getElementById('menu-btn-prev');
    const next = document.getElementById('menu-btn-next');
    if (prev) prev.disabled = currentMenuPage === 0;
    if (next) next.disabled = currentMenuPage >= menuTotalPages - 1;
}

function cambiarPaginaMenu(delta) {
    const destino = currentMenuPage + delta;
    if (destino < 0 || destino >= menuTotalPages) return;
    currentMenuPage = destino;
    mostrarEsqueletos();
    fetchProducts().then(() => {
        renderProducts();
        if (productsGrid) productsGrid.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
}

function renderProducts() {
    if (!productsGrid) return;

    if (products.length === 0) {
        productsGrid.innerHTML = `
            <div class="empty-state">
                <div class="icon">🍽️</div>
                <h3>No encontramos platillos</h3>
                <p>Prueba con otro término de búsqueda o revisa el menú completo.</p>
            </div>`;
        return;
    }

    productsGrid.innerHTML = products.map(product => `
        <article class="product-card">
            <div class="product-img-wrapper">
                <img src="${esc(product.imageUrl || product.image)}" alt="${esc(product.name)}" loading="lazy">
            </div>
            <div class="product-info">
                <span class="product-category">${esc(product.category)}</span>
                <h3 class="product-name">${esc(product.name)}</h3>
                <div class="product-price">
                    ${formatCurrency(product.price)} <small>/ ${esc(product.unit)}</small>
                </div>
                <button class="btn-add" type="button" data-producto-id="${esc(product.id)}">
                    <svg xmlns="http://www.w3.org/2000/svg" width="20" height="20" fill="none"
                         viewBox="0 0 24 24" stroke="currentColor" aria-hidden="true">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6v6m0 0v6m0-6h6m-6 0H6"/>
                    </svg>
                    Agregar al Carrito
                </button>
            </div>
        </article>
    `).join('');

    // Delegación mediante data-* en lugar de onclick inline: no depende de que
    // la función sea global ni rompe si el nombre lleva comillas.
    productsGrid.querySelectorAll('.btn-add').forEach(boton => {
        boton.addEventListener('click', () => addToCart(boton.dataset.productoId));
    });
}

/* ---------------------------------------------------------------------
   Carrito
   ------------------------------------------------------------------ */
function addToCart(productId) {
    const product = products.find(p => mismoId(p.id, productId));
    if (!product) {
        toast('Ese platillo ya no está disponible.', 'error');
        return;
    }

    const existingItem = cart.find(item => mismoId(item.id, productId));
    if (existingItem) {
        if (existingItem.quantity >= 99) {
            toast('Alcanzaste la cantidad máxima de este platillo.', 'aviso');
            return;
        }
        existingItem.quantity += 1;
    } else {
        cart.push({
            id: product.id,
            name: product.name,
            price: product.price,
            image: product.imageUrl || product.image,
            unit: product.unit,
            quantity: 1
        });
    }

    updateCartUI();
    bumpCartIcon();
    toast(`Se agregó ${product.name} al carrito`, 'exito');
}

function bumpCartIcon() {
    if (!cartCount) return;
    cartCount.classList.add('bump');
    setTimeout(() => cartCount.classList.remove('bump'), 200);
}

function removeFromCart(productId) {
    cart = cart.filter(item => !mismoId(item.id, productId));
    updateCartUI();
    toast('Producto eliminado del carrito', 'aviso');
}

function changeQuantity(productId, change) {
    const item = cart.find(i => mismoId(i.id, productId));
    if (!item) return;

    const nueva = item.quantity + change;
    if (nueva <= 0) {
        removeFromCart(productId);
        return;
    }
    if (nueva > 99) {
        toast('Cantidad máxima: 99 por platillo.', 'aviso');
        return;
    }
    item.quantity = nueva;
    updateCartUI();
}

function totalCarrito() {
    return cart.reduce((sum, item) => sum + (Number(item.price) * item.quantity), 0);
}

function updateCartUI() {
    const totalItems = cart.reduce((sum, item) => sum + item.quantity, 0);

    try {
        localStorage.setItem(CART_KEY, JSON.stringify(cart));
    } catch (e) {
        console.warn('No se pudo guardar el carrito.', e);
    }

    if (cartCount) cartCount.textContent = totalItems;
    if (cartTotalPrice) cartTotalPrice.textContent = formatCurrency(totalCarrito());
    if (btnCheckout) btnCheckout.disabled = cart.length === 0;

    if (!cartItemsContainer) return;

    if (cart.length === 0) {
        cartItemsContainer.innerHTML = '<div class="empty-cart-msg">Tu carrito está vacío.</div>';
        return;
    }

    cartItemsContainer.innerHTML = cart.map(item => `
        <div class="cart-item">
            <img src="${esc(item.image)}" alt="${esc(item.name)}">
            <div class="cart-item-info">
                <div class="cart-item-title">${esc(item.name)}</div>
                <div class="cart-item-price">${formatCurrency(item.price)}</div>
                <div class="cart-item-controls">
                    <button class="qty-btn" type="button" data-accion="menos" data-id="${esc(item.id)}" aria-label="Quitar una unidad">−</button>
                    <span>${esc(item.quantity)}</span>
                    <button class="qty-btn" type="button" data-accion="mas" data-id="${esc(item.id)}" aria-label="Añadir una unidad">+</button>
                </div>
            </div>
            <button class="cart-item-remove" type="button" data-accion="quitar" data-id="${esc(item.id)}" aria-label="Eliminar del carrito">&times;</button>
        </div>
    `).join('');

    cartItemsContainer.querySelectorAll('[data-accion]').forEach(boton => {
        boton.addEventListener('click', () => {
            const id = boton.dataset.id;
            const accion = boton.dataset.accion;
            if (accion === 'mas') changeQuantity(id, 1);
            else if (accion === 'menos') changeQuantity(id, -1);
            else removeFromCart(id);
        });
    });
}

function toggleCart(show) {
    if (cartOverlay) cartOverlay.classList.toggle('active', show);
    if (cartSidebar) cartSidebar.classList.toggle('active', show);
    document.body.style.overflow = show ? 'hidden' : '';
}

function cerrarModal(modal) {
    if (modal) modal.classList.remove('active');
    document.body.style.overflow = '';
}

/* ---------------------------------------------------------------------
   Compra
   ------------------------------------------------------------------ */
async function autoFillCheckout() {
    try {
        const res = await apiFetch('/api/perfil');
        if (!res.ok) return;

        const perfil = await res.json();
        const asignar = (id, valor) => {
            const campo = document.getElementById(id);
            if (campo && !campo.value && valor) campo.value = valor;
        };
        // El perfil guarda un solo campo de nombre; se reparte en los dos.
        if (perfil.nombre) {
            const partes = perfil.nombre.trim().split(/\s+/);
            asignar('customer-name', partes[0]);
            if (partes.length > 1) asignar('customer-lastname', partes.slice(1).join(' '));
        }
        asignar('customer-email', perfil.correo);
        asignar('customer-phone', perfil.telefono);
        asignar('customer-address', perfil.direccion);
    } catch (e) {
        // Invitado sin sesión: se rellena a mano, no es un error.
    }
}

/**
 * Envía la compra. Al servidor sólo viajan identificadores y cantidades:
 * el importe se recalcula allí contra el catálogo.
 */
async function generateTicket() {
    const nombre = document.getElementById('customer-name').value.trim();
    const apellido = document.getElementById('customer-lastname').value.trim();
    const correo = document.getElementById('customer-email').value.trim();
    const telefono = document.getElementById('customer-phone').value.trim();
    const direccion = document.getElementById('customer-address').value.trim();

    if (cart.length === 0) {
        toast('El carrito está vacío.', 'error');
        return;
    }
    if (!nombre || !apellido || !correo || !telefono || !direccion) {
        toast('Completa todos los campos para generar el ticket.', 'error');
        return;
    }

    if (btnConfirmOrder) {
        btnConfirmOrder.disabled = true;
        btnConfirmOrder.textContent = 'Procesando…';
    }

    try {
        const respuesta = await apiFetch('/api/pedidos', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                items: cart.map(item => ({ productoId: item.id, cantidad: item.quantity })),
                cliente: { nombre, apellido, correo, telefono, direccion }
            })
        });

        // Antes se ignoraba el resultado: si el pedido fallaba, el cliente veía
        // igualmente su ticket y creía que la compra se había registrado.
        if (!respuesta.ok) {
            let mensaje = 'No se pudo registrar tu pedido. Inténtalo de nuevo.';
            try {
                const error = await respuesta.json();
                if (error && error.error) mensaje = error.error;
            } catch (e) { /* respuesta sin cuerpo JSON */ }
            toast(mensaje, 'error');
            return;
        }

        const pedido = await respuesta.json();
        pintarTicket(pedido, { nombre, apellido, correo, telefono, direccion });

        cart = [];
        updateCartUI();
        if (checkoutForm) checkoutForm.reset();

        cerrarModal(checkoutModal);
        if (ticketModal) ticketModal.classList.add('active');
        toast('¡Pedido confirmado! Ticket generado.', 'exito');

    } catch (error) {
        console.error('Error al guardar el pedido:', error);
        toast('No hay conexión con el servidor. Tu pedido no se registró.', 'error');
    } finally {
        if (btnConfirmOrder) {
            btnConfirmOrder.disabled = false;
            btnConfirmOrder.textContent = 'Generar Ticket';
        }
    }
}

function pintarTicket(pedido, cliente) {
    if (!ticketBody) return;

    // El importe mostrado es el que devolvió el servidor, no el del navegador.
    const total = Number(pedido.total) || 0;
    const subtotal = total / 1.16;
    const iva = total - subtotal;

    const articulos = (pedido.detalles || '')
        .split(', ')
        .filter(Boolean)
        .map(linea => `<div class="ticket-row"><span>${esc(linea)}</span></div>`)
        .join('');

    ticketBody.innerHTML = `
        <div class="ticket-section">
            <h4>Detalles del Pedido</h4>
            <div class="ticket-row"><span>Folio:</span> <span>#${esc(pedido.id)}</span></div>
            <div class="ticket-row"><span>Fecha:</span> <span>${esc(pedido.fecha)}</span></div>
            <div class="ticket-row"><span>Estado:</span> <span>${esc(pedido.estado)}</span></div>
        </div>
        <div class="ticket-section">
            <h4>Cliente</h4>
            <div class="ticket-row"><span>Nombre:</span> <span>${esc(cliente.nombre)} ${esc(cliente.apellido)}</span></div>
            <div class="ticket-row"><span>Correo:</span> <span>${esc(cliente.correo)}</span></div>
            <div class="ticket-row"><span>Teléfono:</span> <span>${esc(cliente.telefono)}</span></div>
            <div class="ticket-row"><span>Dirección:</span> <span>${esc(cliente.direccion)}</span></div>
        </div>
        <div class="ticket-section ticket-items-list">
            <h4>Artículos</h4>
            ${articulos}
        </div>
        <div class="ticket-section">
            <div class="ticket-row"><span>Subtotal:</span> <span>${formatCurrency(subtotal)}</span></div>
            <div class="ticket-row"><span>IVA (16%):</span> <span>${formatCurrency(iva)}</span></div>
            <div class="ticket-row bold"><span>Total:</span> <span>${formatCurrency(total)}</span></div>
        </div>
    `;
}

/* ---------------------------------------------------------------------
   Eventos
   ------------------------------------------------------------------ */
function setupEventListeners() {
    if (cartIcon) cartIcon.addEventListener('click', () => toggleCart(true));
    if (closeCartBtn) closeCartBtn.addEventListener('click', () => toggleCart(false));
    if (cartOverlay) cartOverlay.addEventListener('click', () => toggleCart(false));

    document.addEventListener('keydown', (e) => {
        if (e.key !== 'Escape') return;
        if (cartSidebar && cartSidebar.classList.contains('active')) toggleCart(false);
        if (checkoutModal && checkoutModal.classList.contains('active')) cerrarModal(checkoutModal);
    });

    document.querySelectorAll('form[action$="/logout"]').forEach(form => {
        form.addEventListener('submit', () => localStorage.removeItem(CART_KEY));
    });

    if (btnCheckout) {
        btnCheckout.addEventListener('click', () => {
            if (cart.length === 0) return;
            toggleCart(false);
            if (checkoutModal) {
                checkoutModal.classList.add('active');
                document.body.style.overflow = 'hidden';
                autoFillCheckout();
            }
        });
    }

    if (closeCheckoutModal) closeCheckoutModal.addEventListener('click', () => cerrarModal(checkoutModal));
    if (checkoutModal) {
        checkoutModal.addEventListener('click', (e) => {
            if (e.target === checkoutModal) cerrarModal(checkoutModal);
        });
    }

    if (checkoutForm) {
        checkoutForm.addEventListener('submit', (e) => {
            e.preventDefault();
            generateTicket();
        });
    }

    if (btnCloseTicket) {
        btnCloseTicket.addEventListener('click', () => {
            cerrarModal(ticketModal);
            window.location.href = '/';
        });
    }

    // Buscador con debounce: antes se lanzaba una petición por pulsación.
    const searchInput = document.getElementById('menuSearchInput');
    if (searchInput) {
        searchInput.addEventListener('input', debounce(() => {
            currentMenuPage = 0;
            mostrarEsqueletos();
            fetchProducts().then(renderProducts);
        }, 350));
    }

    const btnPrev = document.getElementById('menu-btn-prev');
    const btnNext = document.getElementById('menu-btn-next');
    if (btnPrev) btnPrev.addEventListener('click', () => cambiarPaginaMenu(-1));
    if (btnNext) btnNext.addEventListener('click', () => cambiarPaginaMenu(1));
}

/* ---------------------------------------------------------------------
   Banner de cookies
   ------------------------------------------------------------------ */
function initCookieBanner() {
    if (document.cookie.split(';').some(item => item.trim().startsWith('cookieConsent='))) return;

    const banner = document.createElement('div');
    banner.className = 'cookie-banner';
    banner.setAttribute('role', 'dialog');
    banner.setAttribute('aria-label', 'Aviso de cookies');
    banner.innerHTML = `
        <div class="cookie-banner-text">
            <h4>🍪 Uso de Cookies</h4>
            <p>Utilizamos cookies para mantener tu sesión y recordar tu carrito. Al continuar navegando aceptas nuestra política de cookies.</p>
        </div>
        <div class="cookie-banner-buttons">
            <button class="btn-cookie-accept" type="button" id="btn-accept-cookies">Aceptar</button>
        </div>`;

    document.body.appendChild(banner);
    // La clase reserva espacio al final de la página mientras el aviso se ve:
    // sin ella el aviso tapaba el último bloque de contenido.
    document.body.classList.add('con-aviso-cookies');
    setTimeout(() => banner.classList.add('show'), 600);

    document.getElementById('btn-accept-cookies').addEventListener('click', () => {
        banner.classList.remove('show');
        document.body.classList.remove('con-aviso-cookies');
        setTimeout(() => banner.remove(), 500);
        const expira = new Date();
        expira.setFullYear(expira.getFullYear() + 1);
        document.cookie = `cookieConsent=true; expires=${expira.toUTCString()}; path=/; SameSite=Lax`;
    });
}

/* ---------------------------------------------------------------------
   Testimonios (API externa)
   ------------------------------------------------------------------ */
async function fetchTestimoniosAPI() {
    const container = document.getElementById('testimonios-container');
    if (!container) return;

    const resenas = [
        '¡La comida aquí es absolutamente deliciosa! El mejor lugar de la ciudad.',
        'Excelente servicio, ingredientes muy frescos y un ambiente increíble.',
        'Definitivamente regresaré. Totalmente recomendado para ir en familia.'
    ];

    try {
        const response = await fetch('https://randomuser.me/api/?results=3&nat=es,mx');
        if (!response.ok) throw new Error('HTTP ' + response.status);

        const data = await response.json();
        container.innerHTML = (data.results || []).map((user, index) => `
            <figure class="card card-hover" style="display:flex;flex-direction:column;align-items:center;text-align:center;">
                <img src="${esc(user.picture.large)}" alt="Fotografía de ${esc(user.name.first)}"
                     style="width:78px;height:78px;border-radius:50%;object-fit:cover;margin-bottom:14px;border:3px solid var(--primary);">
                <blockquote style="font-style:italic;color:var(--muted);line-height:1.6;margin-bottom:18px;">
                    “${esc(resenas[index])}”
                </blockquote>
                <figcaption style="margin-top:auto;">
                    <strong style="display:block;font-size:1.05rem;">${esc(user.name.first)} ${esc(user.name.last)}</strong>
                    <span style="color:var(--muted-light);font-size:0.9rem;">${esc(user.location.city)}, ${esc(user.location.country)}</span>
                </figcaption>
            </figure>
        `).join('');

    } catch (error) {
        console.error('Error al cargar testimonios:', error);
        // Degradación elegante: se muestran las reseñas sin las fotos remotas.
        container.innerHTML = resenas.map(texto => `
            <figure class="card" style="text-align:center;">
                <div style="font-size:2rem;margin-bottom:12px;">⭐️</div>
                <blockquote style="font-style:italic;color:var(--muted);line-height:1.6;">“${esc(texto)}”</blockquote>
                <figcaption style="margin-top:14px;color:var(--muted-light);font-size:0.9rem;">Cliente verificado</figcaption>
            </figure>
        `).join('');
    }
}

/* ---------------------------------------------------------------------
   Arranque
   ------------------------------------------------------------------ */
async function init() {
    initNavToggle();
    initCookieBanner();
    setupEventListeners();
    updateCartUI();

    if (productsGrid) {
        mostrarEsqueletos();
        await fetchProducts();
        renderProducts();
    }

    fetchTestimoniosAPI();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
} else {
    init();
}
