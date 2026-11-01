package com.portafolio.saasventas.config;

import com.portafolio.saasventas.entity.Categoria;
import com.portafolio.saasventas.entity.Empresa;
import com.portafolio.saasventas.entity.Producto;
import com.portafolio.saasventas.entity.Rol;
import com.portafolio.saasventas.entity.Usuario;
import com.portafolio.saasventas.repository.CategoriaRepository;
import com.portafolio.saasventas.repository.EmpresaRepository;
import com.portafolio.saasventas.repository.ProductoRepository;
import com.portafolio.saasventas.repository.RolRepository;
import com.portafolio.saasventas.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.UUID;

@Configuration
@Profile("!test") // 🔥 Le indica a Spring que NO ejecute esto al correr mvnw clean test
public class DataLoader {

    @Bean
    public CommandLineRunner cargarDatosPrueba(
            EmpresaRepository empresaRepository,
            UsuarioRepository usuarioRepository,
            ProductoRepository productoRepository,
            RolRepository rolRepository,
            CategoriaRepository categoriaRepository,
            PasswordEncoder passwordEncoder) {
        return args -> {
            if (empresaRepository.count() == 0) {
                // 1. Empresa: Ferretería Demo
                Empresa demoEmpresa = new Empresa();
                demoEmpresa.setId(UUID.randomUUID());
                demoEmpresa.setRuc("20000000001");
                demoEmpresa.setRazonSocial("Ferretería Demo S.A.C.");
                demoEmpresa.setNombreComercial("Ferretería Demo");
                demoEmpresa.setDireccion("Av. Principal 123");
                demoEmpresa.setTelefono("999888777");
                demoEmpresa.setActivo(true);
                demoEmpresa.setNubefactModoProduccion(false);
                empresaRepository.save(demoEmpresa);

                // 2. Rol (Requerido por Usuario)
                Rol adminRol = new Rol();
                adminRol.setNombre("SUPERADMIN");
                rolRepository.save(adminRol);

                // 3. Usuario Administrador 
                Usuario demoUser = new Usuario();
                demoUser.setNombreCompleto("Admin Demo"); 
                demoUser.setEmail("admin@demo.com");
                demoUser.setPasswordHash(passwordEncoder.encode("admin123")); 
                demoUser.setRol(adminRol); 
                demoUser.setEmpresa(demoEmpresa);
                demoUser.setActivo(true);
                usuarioRepository.save(demoUser);

                // 4. Categoría (Requerida por Producto)
                Categoria categoriaDemo = new Categoria();
                categoriaDemo.setNombre("Herramientas");
                categoriaDemo.setEmpresa(demoEmpresa);
                categoriaRepository.save(categoriaDemo);

                // 5. Creación de 50 Productos (T10 Paginación)
                for (int i = 1; i <= 50; i++) {
                    Producto p = new Producto();
                    p.setNombre("Producto Demo " + i);
                    p.setPrecioCompra(new BigDecimal("5.00").add(new BigDecimal(i))); 
                    p.setPrecioVenta(new BigDecimal("10.00").add(new BigDecimal(i)));
                    p.setStockActual(100);
                    p.setStockMinimo(10);
                    p.setActivo(true);
                    p.setEmpresa(demoEmpresa);
                    p.setCategoria(categoriaDemo); 
                    productoRepository.save(p);
                }
            }
        };
    }
}
