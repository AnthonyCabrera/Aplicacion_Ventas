package com.aplicacionventas.app.ui.historial

import androidx.lifecycle.SavedStateHandle
import com.aplicacionventas.app.data.*
import com.aplicacionventas.app.data.local.*
import com.aplicacionventas.app.ui.catalogo.MainDispatcherRule
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class HistorialViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private fun venta(id: Long, cliente: Long = 1, fecha: String = "2026-12-15T06:00:00Z",
        total: Long = 1000, pago: Long = 0): VentaHistorial = VentaCompleta(
        VentaEntidad(id, "clave$id", "Venta", cliente, "Ana", Instant.parse(fecha).toEpochMilli()),
        listOf(DetalleVentaEntidad(1, id, 1, "Original", 1, 200, total)),
        if (pago == 0L) emptyList() else listOf(PagoEntidad(1, id, pago, 0))
    ).alHistorial()

    @Test fun fechasLocalesIncluyenTodoElDiaSinConfundirUtc() {
        val ventas = listOf(
            venta(1, fecha = "2026-12-15T05:59:59.999Z"),
            venta(2, fecha = "2026-12-15T06:00:00Z"),
            venta(3, fecha = "2026-12-16T05:59:59.999Z"),
            venta(4, fecha = "2026-12-16T06:00:00Z"))
        val filtro = FiltrosHistorial(desde = "2026-12-15", hasta = "2026-12-15")
        assertEquals(listOf(2L, 3L), filtrarVentas(ventas, filtro, ZoneId.of("America/Mexico_City"))
            .map { it.registro.venta.id })
        val cambioHorario = listOf(
            venta(5, fecha = "2026-03-08T05:00:00Z"),
            venta(6, fecha = "2026-03-09T03:59:59Z"),
            venta(7, fecha = "2026-03-09T04:00:00Z"))
        assertEquals(listOf(5L, 6L), filtrarVentas(cambioHorario,
            FiltrosHistorial(desde = "2026-03-08", hasta = "2026-03-08"),
            ZoneId.of("America/New_York")).map { it.registro.venta.id })
    }

    @Test fun filtrosCombinadosDistinguenHomonimosYTotalCeroEsLiquidado() {
        val ventas = listOf(venta(1), venta(2, cliente = 2),
            venta(3, total = 0), venta(4, pago = 1000), venta(5, pago = 500))
        assertEquals(listOf(1L, 5L), filtrarVentas(ventas,
            FiltrosHistorial(clienteId = 1, pago = EstadoPago.CON_DEUDA)).map { it.registro.venta.id })
        assertEquals(listOf(3L, 4L), filtrarVentas(ventas,
            FiltrosHistorial(pago = EstadoPago.LIQUIDADA)).map { it.registro.venta.id })
        assertEquals(listOf(2L), filtrarVentas(ventas,
            FiltrosHistorial(clienteId = 2)).map { it.registro.venta.id })
    }

    @Test fun fechasInvalidasNoSeNormalizanSilenciosamente() {
        listOf(
            FiltrosHistorial(desde = "2026-02-30"),
            FiltrosHistorial(desde = "15/12/2026"),
            FiltrosHistorial(desde = "2026-12-16", hasta = "2026-12-15")
        ).forEach { filtro ->
            assertThrows(IllegalArgumentException::class.java) { filtrarVentas(emptyList(), filtro) }
        }
    }

    @Test fun importesExactosPerdidaYPagosSeparadosYOverflow() {
        val original = venta(1).registro
        val varios = original.copy(
            detalles = listOf(
                DetalleVentaEntidad(1, 1, 1, "A", 3, 3000, 5000),
                DetalleVentaEntidad(2, 1, 2, "B", 2, 2000, 1000)),
            pagos = listOf(PagoEntidad(1, 1, 10000, 0), PagoEntidad(2, 1, 2000, 1))
        ).alHistorial()
        assertEquals(17000L, varios.total)
        assertEquals(4000L, varios.ganancia)
        assertEquals(12000L, varios.pagado)
        assertEquals(5000L, varios.pendiente)
        assertEquals(-200L, venta(2, total = 0).ganancia)
        assertThrows(IllegalArgumentException::class.java) {
            original.copy(detalles = listOf(original.detalles.single().copy(
                precioCentavos = Long.MAX_VALUE, cantidad = 2))).alHistorial()
        }
        assertThrows(IllegalArgumentException::class.java) {
            original.copy(pagos = listOf(PagoEntidad(1, 1, 1001, 0))).alHistorial()
        }
    }

    @Test fun observaCambiosRestauraFiltrosYSeleccionYValidaSinPerderDetalle() = runTest {
        val flujo = MutableStateFlow(listOf(venta(1), venta(2, cliente = 2)))
        val repo = object : HistorialRepositorio { override fun observar() = flujo }
        val guardado = SavedStateHandle()
        val vm = HistorialViewModel(repo, guardado)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect() }
        runCurrent()
        vm.filtrar(FiltrosHistorial(clienteId = 2)); vm.abrir(2); runCurrent()
        assertEquals(2L, vm.estado.value.visibles.single().registro.venta.id)
        flujo.value = flujo.value + venta(3, cliente = 2)
        runCurrent()
        assertEquals(2, vm.estado.value.visibles.size)
        // Simula las claves que Android restaura tras recrear el proceso.
        val restaurado = SavedStateHandle(guardado.keys().associateWith { guardado.get<Any?>(it) })
        val otro = HistorialViewModel(repo, restaurado)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { otro.estado.collect() }
        runCurrent()
        assertEquals(2L, otro.seleccionada.value)
        assertEquals(2L, otro.estado.value.filtros.clienteId)
        otro.filtrar(otro.estado.value.filtros.copy(desde = "incorrecta")); runCurrent()
        assertNotNull(otro.estado.value.errorFiltro)
        assertEquals(3, otro.estado.value.ventas.size)
        assertTrue(otro.estado.value.visibles.isEmpty())
        otro.cerrar(); assertNull(otro.seleccionada.value)
    }

    @Test fun errorDeLecturaSePuedeReintentar() = runTest {
        var falla = true
        val repo = object : HistorialRepositorio {
            override fun observar() = flow {
                if (falla) throw java.io.IOException()
                emit(listOf(venta(1)))
            }
        }
        val vm = HistorialViewModel(repo, SavedStateHandle())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect() }
        runCurrent()
        assertFalse(vm.estado.value.cargando)
        assertNotNull(vm.estado.value.error)
        falla = false; vm.reintentar(); runCurrent()
        assertNull(vm.estado.value.error)
        assertEquals(1, vm.estado.value.visibles.size)
    }
}
