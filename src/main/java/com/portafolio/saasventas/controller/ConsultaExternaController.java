package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.service.ConsultaExternaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@CrossOrigin(origins = "*") // 🔥 EL PUENTE DE ACCESO PARA REACT QUE NOS FALTABA
@RestController
@RequestMapping("/api/consultas")
public class ConsultaExternaController {

    @Autowired
    private ConsultaExternaService consultaExternaService;

    @GetMapping("/ruc")
    public ResponseEntity<String> consultarRuc(@RequestParam String numero) {
        try {
            return ResponseEntity.ok(consultaExternaService.consultarRuc(numero));
        } catch (Exception e) {
            // Esto imprimirá el error real en tu terminal de VS Code si la API de SUNAT rechaza el token
            System.out.println(" ERROR AL CONSULTAR RUC: " + e.getMessage());
            return ResponseEntity.badRequest().body("{\"error\": \"Servicio inactivo o RUC no encontrado.\"}");
        }
    }
}