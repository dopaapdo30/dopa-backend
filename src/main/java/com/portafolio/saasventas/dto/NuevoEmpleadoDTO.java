package com.portafolio.saasventas.dto;

import lombok.Data;

@Data
public class NuevoEmpleadoDTO {
    private String nombre;
    private String email;
    private String password;
    private String rol; // Recibirá "CAJERO", "ALMACEN", "CONSULTOR", etc.
    private String dni;
}
