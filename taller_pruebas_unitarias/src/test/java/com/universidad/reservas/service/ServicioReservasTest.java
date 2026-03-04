package com.universidad.reservas.service;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import com.universidad.reservas.model.Habitacion;
import com.universidad.reservas.model.Reserva;
import com.universidad.reservas.model.TipoHabitacion;

/**
 * TALLER: Pruebas Unitarias con JUnit 5 y Mockito
 * Sistema de Reservas de Hotel
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ServicioReservas - Taller de Pruebas Unitarias")
class ServicioReservasTest {

    @Mock
    private PasarelaPago pasarelaPago;

    @Mock
    private ServicioNotificacion servicioNotificacion;

    private ServicioReservas servicioReservas;

    private Habitacion habitacionDisponible;
    private Habitacion habitacionNoDisponible;
    private LocalDate hoy;
    private LocalDate manana;

    @BeforeEach
    void setUp() {
        servicioReservas = new ServicioReservas(pasarelaPago, servicioNotificacion);

        habitacionDisponible = new Habitacion("HAB-101", TipoHabitacion.DOBLE, 120.0, true);
        habitacionNoDisponible = new Habitacion("HAB-102", TipoHabitacion.SENCILLA, 90.0, false);

        hoy = LocalDate.now();
        manana = hoy.plusDays(1);
    }

    @Nested
    @DisplayName("Camino feliz - Reservas exitosas")
    class CaminoFeliz {

        @Test
        @DisplayName("Debe crear una reserva exitosa para una estancia de 3 noches")
        void debeCrearReservaExitosaParaTresNoches() {
            when(pasarelaPago.procesarCobro(eq("Carlos Pérez"), eq(360.0))).thenReturn(true);

            Reserva reserva = servicioReservas.crearReserva("Carlos Pérez", habitacionDisponible,hoy, hoy.plusDays(3));

            assertNotNull(reserva);
            assertEquals("Carlos Pérez", reserva.huesped());
            assertEquals(360.0, reserva.totalPagado());
            assertNotNull(reserva.codigoReserva());
        }

        @Test
        @DisplayName("Debe aplicar 10% de descuento para estancias de 7+ noches")
        void debeAplicarDescuentoParaEstanciaLarga() {
            when(pasarelaPago.procesarCobro(eq("Ana López"), eq(756.0))).thenReturn(true);

            Reserva reserva = servicioReservas.crearReserva( "Ana López", habitacionDisponible, hoy, hoy.plusDays(7));

            assertEquals(756.0, reserva.totalPagado());
        }
    }

    @Nested
    @DisplayName("Manejo de errores - Excepciones esperadas")
    class ManejoErrores {

        @Test
        @DisplayName("Debe lanzar IllegalStateException si la habitación NO está disponible")
        void debeLanzarExcepcionSiHabitacionNoDisponible() {
            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    servicioReservas.crearReserva("María Ruiz", habitacionNoDisponible, hoy, manana));

            assertTrue(ex.getMessage().contains("no está disponible"));
        }

        @Test
        @DisplayName("Debe lanzar IllegalArgumentException si la fecha de salida no es posterior a la de entrada")
        void debeLanzarExcepcionSiFechasSonInvalidas() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                    servicioReservas.crearReserva("Pedro Díaz", habitacionDisponible, hoy, hoy));

            assertTrue(ex.getMessage().contains("fecha de salida"));
        }

        @Test
        @DisplayName("Debe lanzar IllegalStateException cuando el pago es rechazado")
        void debeLanzarExcepcionSiPagoRechazado() {
            when(pasarelaPago.procesarCobro(anyString(), anyDouble())).thenReturn(false);

            IllegalStateException ex = assertThrows(
                    IllegalStateException.class,
                    () -> servicioReservas.crearReserva("Carlos Pérez", habitacionDisponible, hoy, manana));

            assertTrue(ex.getMessage().toLowerCase().contains("rechazado"));
        }
    }

    @Nested
    @DisplayName("Verificación de interacciones con mocks")
    class VerificacionInteracciones {

        @Test
        @DisplayName("Debe enviar notificación exactamente UNA vez después de una reserva exitosa")
        void debeEnviarNotificacionUnaVez() {
            when(pasarelaPago.procesarCobro(anyString(), anyDouble())).thenReturn(true);

            servicioReservas.crearReserva("Laura Gómez", habitacionDisponible, hoy, manana);

            verify(servicioNotificacion, times(1)).enviarConfirmacion(any(Reserva.class));
        }

        @Test
        @DisplayName("NO debe enviar notificación si el pago fue rechazado")
        void noDebeEnviarNotificacionSiPagoFalla() {
            when(pasarelaPago.procesarCobro(anyString(), anyDouble())).thenReturn(false);

            assertThrows(
                    IllegalStateException.class,
                    () -> servicioReservas.crearReserva("Carlos Pérez", habitacionDisponible, hoy, manana));

            verify(servicioNotificacion, never()).enviarConfirmacion(any());
        }

        @Test
        @DisplayName("Debe llamar a procesarCobro con el monto correcto (sin descuento)")
        void debeCobraMontoCorrectoSinDescuento() {
            when(pasarelaPago.procesarCobro(anyString(), anyDouble())).thenReturn(true);

            servicioReservas.crearReserva(
                    "Luis García",
                    habitacionDisponible,
                    hoy,
                    hoy.plusDays(2));

            verify(pasarelaPago).procesarCobro("Luis García", 240.0);
        }
    }

    @Nested
    @DisplayName("Bonus - Cálculo del total")
    class CalculoTotal {

        @Test
        @DisplayName("calcularTotal: sin descuento para menos de 7 noches")
        void calcularTotalSinDescuento() {
            double total = servicioReservas.calcularTotal(100.0, 5);
            assertEquals(500.0, total);
        }

        @Test
        @DisplayName("calcularTotal: con descuento del 10% para 7+ noches")
        void calcularTotalConDescuento() {
            double total = servicioReservas.calcularTotal(200.0, 10);
            assertEquals(1800.0, total);
        }
    }
}

