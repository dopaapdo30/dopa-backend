package com.portafolio.saasventas.security;

import java.util.UUID;

// Ahora el sobre viaja desde el Backend hacia React llevando el Token, la identidad y el ROL
public record AuthResponse(
    String token,
    UUID empresaId,
    UUID usuarioId,
    String rol // <-- ¡NUEVO DATO QUE REACT NECESITA!
) {}
