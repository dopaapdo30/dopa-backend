package com.portafolio.saasventas.service;

import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class ConsultaExternaService {

    private final RestTemplate restTemplate = new RestTemplate();

    public String consultarRuc(String ruc) {
        // Usamos la capa v1 abierta que NO requiere token para el RUC
        String url = "https://api.apis.net.pe/v1/ruc?numero=" + ruc;
        
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, null, String.class);
        return response.getBody();
    }
}
