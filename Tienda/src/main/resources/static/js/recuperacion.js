const campoToken = document.querySelector('#tokenRecuperacion');
const fragmento = new URLSearchParams(window.location.hash.slice(1));
const token = fragmento.get('token');

if (token && /^[\w-]{43}$/.test(token)) {
    campoToken.value = token;
}
if (window.location.hash) {
    history.replaceState(null, '', window.location.pathname + window.location.search);
}
if (!campoToken.value) {
    document.querySelector('#enlaceAusente').hidden = false;
    campoToken.form.querySelector('button[type="submit"]').disabled = true;
}
