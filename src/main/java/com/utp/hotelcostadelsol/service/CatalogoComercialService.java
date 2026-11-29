package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.utp.hotelcostadelsol.dao.IPaqueteDAO;
import com.utp.hotelcostadelsol.dao.IPlatoRestauranteDAO;
import com.utp.hotelcostadelsol.dao.IServicioAdicionalDAO;
import com.utp.hotelcostadelsol.dao.PaqueteDAO;
import com.utp.hotelcostadelsol.dao.PlatoRestauranteDAO;
import com.utp.hotelcostadelsol.dao.ServicioAdicionalDAO;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import com.utp.hotelcostadelsol.model.dto.PlatoRestauranteDTO;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Servicio de negocio para el catalogo comercial (paquetes, carta de restaurante y servicios adicionales),
 * con cache en memoria de Google Guava e inyeccion de dependencias (SOLID DIP).
 */
public class CatalogoComercialService {

    private final IPaqueteDAO paqueteDAO;
    private final IPlatoRestauranteDAO platoDAO;
    private final IServicioAdicionalDAO servicioDAO;

    private final Cache<String, List<PaqueteDTO>> cachePaquetes = CacheBuilder.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .build();

    private final Cache<String, List<PlatoRestauranteDTO>> cachePlatos = CacheBuilder.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .build();

    private final Cache<String, List<ServicioAdicionalDTO>> cacheServicios = CacheBuilder.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .build();

    public CatalogoComercialService() {
        this(new PaqueteDAO(), new PlatoRestauranteDAO(), new ServicioAdicionalDAO());
    }

    public CatalogoComercialService(IPaqueteDAO paqueteDAO, IPlatoRestauranteDAO platoDAO,
                                    IServicioAdicionalDAO servicioDAO) {
        this.paqueteDAO = Preconditions.checkNotNull(paqueteDAO, "IPaqueteDAO requerido");
        this.platoDAO = Preconditions.checkNotNull(platoDAO, "IPlatoRestauranteDAO requerido");
        this.servicioDAO = Preconditions.checkNotNull(servicioDAO, "IServicioAdicionalDAO requerido");
    }

    public List<PaqueteDTO> listarPaquetes() {
        try {
            return cachePaquetes.get("ACTIVOS", paqueteDAO::findAllActivos);
        } catch (ExecutionException e) {
            return paqueteDAO.findAllActivos();
        }
    }

    public Optional<PaqueteDTO> buscarPaquetePorId(int idPaquete) {
        if (idPaquete <= 0) {
            return Optional.empty();
        }
        return listarPaquetes().stream()
                .filter(p -> p.getIdPaquete() != null && p.getIdPaquete() == idPaquete)
                .findFirst()
                .or(() -> paqueteDAO.findById(idPaquete));
    }

    public Optional<PaqueteDTO> buscarPaquetePorCodigo(String codigo) {
        if (StringUtils.isBlank(codigo)) {
            return Optional.empty();
        }
        String clean = codigo.trim();
        return listarPaquetes().stream()
                .filter(p -> StringUtils.equalsIgnoreCase(p.getCodigo(), clean))
                .findFirst()
                .or(() -> paqueteDAO.findByCodigo(clean));
    }

    public List<PlatoRestauranteDTO> listarPlatos() {
        try {
            return cachePlatos.get("TODOS", platoDAO::findAllActivos);
        } catch (ExecutionException e) {
            return platoDAO.findAllActivos();
        }
    }

    public List<PlatoRestauranteDTO> listarPlatosPorCategoria(String categoria) {
        if (StringUtils.isBlank(categoria) || "todos".equalsIgnoreCase(categoria.trim())) {
            return listarPlatos();
        }
        String clean = categoria.trim().toLowerCase();
        try {
            return cachePlatos.get("CAT_" + clean, () -> platoDAO.findByCategoria(clean));
        } catch (ExecutionException e) {
            return platoDAO.findByCategoria(clean);
        }
    }

    public List<ServicioAdicionalDTO> listarServiciosAdicionales() {
        try {
            return cacheServicios.get("ACTIVOS", servicioDAO::findAllActivos);
        } catch (ExecutionException e) {
            return servicioDAO.findAllActivos();
        }
    }

    public Optional<ServicioAdicionalDTO> buscarServicioPorId(int idServicio) {
        if (idServicio <= 0) {
            return Optional.empty();
        }
        return listarServiciosAdicionales().stream()
                .filter(s -> s.getIdServicio() != null && s.getIdServicio() == idServicio)
                .findFirst()
                .or(() -> servicioDAO.findById(idServicio));
    }

    public void invalidarCache() {
        cachePaquetes.invalidateAll();
        cachePlatos.invalidateAll();
        cacheServicios.invalidateAll();
    }
}
