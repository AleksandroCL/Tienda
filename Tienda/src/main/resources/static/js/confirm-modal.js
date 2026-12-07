(() => {
    const dialogo = document.getElementById('modalEliminar');
    if (!dialogo || !window.bootstrap) return;

    const modal = bootstrap.Modal.getOrCreateInstance(dialogo, {backdrop: false});
    const cancelar = document.getElementById('modalCancelar');
    const confirmar = document.getElementById('modalConfirmar');
    let formulario = null;
    let origen = null;

    document.addEventListener('submit', (evento) => {
        if (!evento.target.matches('.delete-form')) return;
        evento.preventDefault();
        formulario = evento.target;
        origen = evento.submitter || document.activeElement;
        modal.show();
    });
    dialogo.addEventListener('shown.bs.modal', () => cancelar.focus());
    dialogo.addEventListener('hidden.bs.modal', () => {
        origen?.focus();
        formulario = null;
        origen = null;
    });
    dialogo.addEventListener('click', (evento) => {
        if (evento.target === dialogo) modal.hide();
    });
    confirmar.addEventListener('click', () => {
        if (formulario) HTMLFormElement.prototype.submit.call(formulario);
    });
})();
