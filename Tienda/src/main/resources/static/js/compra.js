const formularioPago = document.querySelector('#form-pago');

if (formularioPago) {
    const boton = formularioPago.querySelector('button[type="submit"]');
    formularioPago.addEventListener('submit', () => {
        boton.disabled = true;
        boton.textContent = 'Procesando pago';
        formularioPago.setAttribute('aria-busy', 'true');
    });
    window.addEventListener('pageshow', () => {
        boton.disabled = false;
        boton.textContent = 'Pagar';
        formularioPago.removeAttribute('aria-busy');
    });
}

document.querySelectorAll('[data-codigo-url]').forEach(control => {
    const revelar = control.querySelector('[data-revelar]');
    const copiar = control.querySelector('[data-copiar]');
    const estado = control.querySelector('[data-licencia-estado]');
    const mascara = revelar.textContent.trim();
    let codigo = null;

    function mostrar(valor) {
        codigo = valor;
        revelar.textContent = valor || mascara;
        revelar.setAttribute('aria-pressed', String(Boolean(valor)));
        revelar.setAttribute('aria-label', valor ? 'Ocultar código' : 'Mostrar código');
        copiar.hidden = !valor;
    }

    revelar.addEventListener('click', async () => {
        estado.textContent = '';
        if (codigo) {
            mostrar(null);
            return;
        }
        revelar.disabled = true;
        try {
            const respuesta = await fetch(control.dataset.codigoUrl, {
                cache: 'no-store', headers: {Accept: 'text/plain'}
            });
            const tipo = respuesta.headers.get('Content-Type') || '';
            if (!respuesta.ok || respuesta.redirected || !tipo.startsWith('text/plain')) throw new Error();
            mostrar((await respuesta.text()).trim());
        } catch {
            estado.textContent = 'No se pudo mostrar el código. Comprueba tu sesión e inténtalo de nuevo.';
        } finally {
            revelar.disabled = false;
        }
    });

    copiar.addEventListener('click', async () => {
        if (!codigo) return;
        try {
            await navigator.clipboard.writeText(codigo);
            estado.textContent = 'Código copiado.';
        } catch {
            estado.textContent = 'Selecciona el código visible y cópialo con el teclado.';
        }
    });

    window.addEventListener('pagehide', () => {
        mostrar(null);
        estado.textContent = '';
    });
});
