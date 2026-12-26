
function obtenerToken() {
    return localStorage.getItem("token");
}

function obtenerUsuario() {
    const texto = localStorage.getItem("usuario");
    if (texto === null) {
        return null;
    }
    return JSON.parse(texto);
}

function guardarSesion(respuesta) {
    localStorage.setItem("token", respuesta.token);
    localStorage.setItem("usuario", JSON.stringify(respuesta.usuario));
}

function cerrarSesion() {
    localStorage.removeItem("token");
    localStorage.removeItem("usuario");
}


async function llamarApi(metodo, ruta, cuerpo) {
    const opciones = {
        method: metodo,
        headers: { "Content-Type": "application/json" }
    };

    const token = obtenerToken();
    if (token !== null) {
        opciones.headers["Authorization"] = "Bearer " + token;
    }
    if (cuerpo !== undefined) {
        opciones.body = JSON.stringify(cuerpo);
    }

    let respuesta;
    try {
        respuesta = await fetch(API_URL + ruta, opciones);
    } catch (e) {
        throw new Error("No se pudo conectar con la API (" + API_URL + "). ¿Está encendido el backend?");
    }

    
    const texto = await respuesta.text();
    let datos;
    try {
        datos = JSON.parse(texto);
    } catch (e) {
        datos = texto;
    }

    if (!respuesta.ok) {
        
        if (respuesta.status === 401 && token !== null) {
            cerrarSesion();
            actualizarMenu();
        }
        if (typeof datos === "string") {
            throw new Error(datos);
        }
        throw new Error(datos.error);
    }
    return datos;
}
