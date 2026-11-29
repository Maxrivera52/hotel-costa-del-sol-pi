package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.dao.HabitacionDAO;
import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IPagoDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.ITipoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.PagoDAO;
import com.utp.hotelcostadelsol.dao.ReservaDAO;
import com.utp.hotelcostadelsol.dao.TipoHabitacionDAO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteIngresosResumenDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteOcupacionDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Servicio gerencial para generacion de reportes filtrados por periodo:
 * Reservas, Ocupacion por categoria e Ingresos/Pagos reales cobrados (CU12 / RF11 / RN09).
 */
public class ReporteService {

    private final IReservaDAO reservaDAO;
    private final IHabitacionDAO habitacionDAO;
    private final ITipoHabitacionDAO tipoHabitacionDAO;
    private final IPagoDAO pagoDAO;

    public ReporteService() {
        this(new ReservaDAO(), new HabitacionDAO(), new TipoHabitacionDAO(), new PagoDAO());
    }

    public ReporteService(IReservaDAO reservaDAO, IHabitacionDAO habitacionDAO,
                          ITipoHabitacionDAO tipoHabitacionDAO, IPagoDAO pagoDAO) {
        this.reservaDAO = Preconditions.checkNotNull(reservaDAO, "IReservaDAO requerido");
        this.habitacionDAO = Preconditions.checkNotNull(habitacionDAO, "IHabitacionDAO requerido");
        this.tipoHabitacionDAO = Preconditions.checkNotNull(tipoHabitacionDAO, "ITipoHabitacionDAO requerido");
        this.pagoDAO = Preconditions.checkNotNull(pagoDAO, "IPagoDAO requerido");
    }

    /**
     * Genera el consolidado gerencial para el intervalo [fechaInicio, fechaFin] inclusive.
     */
    public ReporteIngresosResumenDTO generarReportePeriodo(LocalDate fechaInicio, LocalDate fechaFin) {
        Preconditions.checkNotNull(fechaInicio, "La fecha de inicio es obligatoria.");
        Preconditions.checkNotNull(fechaFin, "La fecha de fin es obligatoria.");
        Preconditions.checkArgument(!fechaFin.isBefore(fechaInicio),
                "La fecha de fin no puede ser anterior a la fecha de inicio.");

        LocalDate limiteExclusivo = fechaFin.plusDays(1);
        long diasPeriodo = ChronoUnit.DAYS.between(fechaInicio, limiteExclusivo);

        // 1. Reservas cuya estadia intersecta [fechaInicio, fechaFin]
        List<ReservaDTO> reservasPeriodo = reservaDAO.findAll().stream()
                .filter(r -> r.getFechaCheckin() != null && r.getFechaCheckout() != null
                        && r.getFechaCheckin().isBefore(limiteExclusivo)
                        && r.getFechaCheckout().isAfter(fechaInicio))
                .collect(Collectors.toList());

        BigDecimal montoReservado = reservasPeriodo.stream()
                .filter(r -> !"CANCELADA".equalsIgnoreCase(r.getEstado()) && r.getMontoTotal() != null)
                .map(ReservaDTO::getMontoTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        // 2. Ocupacion por categoria de habitacion
        List<TipoHabitacionDTO> tipos = tipoHabitacionDAO.findAll();
        List<HabitacionDTO> habitaciones = habitacionDAO.findAll();
        List<ReporteOcupacionDTO> ocupaciones = new ArrayList<>();

        for (TipoHabitacionDTO tipo : tipos) {
            int habActivas = (int) habitaciones.stream()
                    .filter(h -> h.isActivo() && h.getIdTipo() == tipo.getIdTipo())
                    .count();
            long nochesDisponibles = habActivas * diasPeriodo;

            List<ReservaDTO> resTipoActivas = reservasPeriodo.stream()
                    .filter(r -> !"CANCELADA".equalsIgnoreCase(r.getEstado())
                            && r.getIdTipoHabitacion() != null && r.getIdTipoHabitacion() == tipo.getIdTipo())
                    .collect(Collectors.toList());

            long nochesOcupadas = 0L;
            for (ReservaDTO r : resTipoActivas) {
                LocalDate ini = r.getFechaCheckin().isAfter(fechaInicio) ? r.getFechaCheckin() : fechaInicio;
                LocalDate fin = r.getFechaCheckout().isBefore(limiteExclusivo) ? r.getFechaCheckout() : limiteExclusivo;
                if (fin.isAfter(ini)) {
                    nochesOcupadas += ChronoUnit.DAYS.between(ini, fin);
                }
            }

            BigDecimal porcentaje = BigDecimal.ZERO;
            if (nochesDisponibles > 0) {
                porcentaje = BigDecimal.valueOf(nochesOcupadas)
                        .multiply(new BigDecimal("100"))
                        .divide(BigDecimal.valueOf(nochesDisponibles), 2, RoundingMode.HALF_UP);
            }

            ocupaciones.add(new ReporteOcupacionDTO(
                    tipo.getIdTipo(),
                    tipo.getNombre(),
                    habActivas,
                    nochesDisponibles,
                    nochesOcupadas,
                    porcentaje,
                    resTipoActivas.size()
            ));
        }

        // 3. Pagos reales verificados en el periodo (RN09: distingue reservas de pagos recibidos)
        List<PagoDTO> pagosPeriodo = pagoDAO.findAll().stream()
                .filter(p -> "VERIFICADO".equalsIgnoreCase(p.getEstadoPago())
                        && p.getFechaPago() != null
                        && !p.getFechaPago().toLocalDate().isBefore(fechaInicio)
                        && !p.getFechaPago().toLocalDate().isAfter(fechaFin))
                .collect(Collectors.toList());

        BigDecimal montoCobrado = BigDecimal.ZERO;
        Map<String, BigDecimal> porMetodo = new LinkedHashMap<>();
        for (PagoDTO p : pagosPeriodo) {
            BigDecimal m = p.getMonto() != null ? p.getMonto() : BigDecimal.ZERO;
            montoCobrado = montoCobrado.add(m);
            String metodo = StringUtils.defaultIfBlank(p.getMetodoPago(), "OTRO");
            porMetodo.merge(metodo, m, BigDecimal::add);
        }

        ReporteIngresosResumenDTO resumen = new ReporteIngresosResumenDTO();
        resumen.setFechaInicio(fechaInicio);
        resumen.setFechaFin(fechaFin);
        resumen.setTotalReservasPeriodo(reservasPeriodo.size());
        resumen.setMontoTotalReservado(montoReservado);
        resumen.setCantidadPagosVerificados(pagosPeriodo.size());
        resumen.setMontoTotalCobrado(montoCobrado.setScale(2, RoundingMode.HALF_UP));
        resumen.setIngresosPorMetodo(porMetodo);
        resumen.setReservas(reservasPeriodo);
        resumen.setPagos(pagosPeriodo);
        resumen.setOcupacionPorTipo(ocupaciones);
        return resumen;
    }
}
