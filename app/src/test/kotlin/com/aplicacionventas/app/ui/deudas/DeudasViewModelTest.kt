package com.aplicacionventas.app.ui.deudas

import androidx.lifecycle.SavedStateHandle
import com.aplicacionventas.app.data.*
import com.aplicacionventas.app.ui.catalogo.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class DeudasViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private class Falso : DeudasRepositorio {
        val registrados = mutableMapOf<String, ResultadoAbono>()
        var llamadas = 0
        var falloTrasGuardar = false
        var invalido = false
        var falloLectura = false
        var ultima: SolicitudAbono? = null
        override fun observar(): Flow<List<CuentaCliente>> = flow {
            if (falloLectura) throw IOException()
            emit(emptyList())
        }
        override suspend fun registrar(solicitud: SolicitudAbono): ResultadoAbono {
            llamadas++; ultima = solicitud
            delay(10)
            if (invalido) throw IllegalArgumentException("El importe supera el pendiente.")
            val r = registrados.getOrPut(solicitud.clave) {
                ResultadoAbono(solicitud.ventaId, solicitud.importe, 0, 0, 0)
            }
            if (falloTrasGuardar) throw IOException()
            return r
        }
    }

    @Test fun dobleToqueYEdicionDuranteGuardadoNoDuplicanNiCambianElAbono() = runTest {
        val repo = Falso(); val vm = DeudasViewModel(repo, SavedStateHandle())
        vm.abrir(7); vm.editar(importe = "50.00")
        vm.guardar(); vm.guardar(); vm.editar(importe = "100.00"); vm.cerrar()
        assertTrue(vm.formulario.value.guardando)
        assertTrue(vm.formulario.value.abierto)
        advanceUntilIdle()
        assertEquals(1, repo.llamadas)
        assertEquals(5000L, repo.ultima!!.importe)
        assertEquals(7L, vm.formulario.value.resultado!!.ventaId)
        vm.guardar(); advanceUntilIdle(); assertEquals(1, repo.llamadas)
        vm.cerrar(); assertFalse(vm.formulario.value.abierto)
    }

    @Test fun resultadoInciertoRestauraIntencionYReintentaSinNuevoPago() = runTest {
        val repo = Falso().apply { falloTrasGuardar = true }
        val guardado = SavedStateHandle()
        val vm = DeudasViewModel(repo, guardado)
        vm.abrir(7); vm.editar(importe = "70.00", excedente = true)
        val clave = vm.formulario.value.clave
        vm.guardar(); advanceUntilIdle()
        assertNotNull(vm.formulario.value.error)
        assertFalse(vm.formulario.value.editable)
        vm.editar(importe = "99.00")
        vm.cerrar()
        val restaurado = SavedStateHandle(guardado.keys().associateWith { guardado.get<Any?>(it) })
        val otro = DeudasViewModel(repo, restaurado)
        otro.abrir(8) // La confirmación sin resultado sigue siendo la venta 7.
        assertEquals(7L, otro.formulario.value.ventaId)
        assertEquals("70.00", otro.formulario.value.importe)
        assertEquals(clave, otro.formulario.value.clave)
        repo.falloTrasGuardar = false
        otro.guardar(); advanceUntilIdle()
        assertNotNull(otro.formulario.value.resultado)
        assertEquals(1, repo.registrados.size)
        assertEquals(clave, repo.ultima!!.clave)
        assertTrue(repo.ultima!!.guardarExcedente)
    }

    @Test fun entradasInvalidasNoLlamanAlRepositorioYRechazoPermiteCorregir() = runTest {
        val repo = Falso(); val vm = DeudasViewModel(repo, SavedStateHandle())
        vm.abrir(1)
        listOf("", "0", "-1", "1.001", "92233720368547758.08").forEach {
            vm.editar(importe = it); vm.guardar(); advanceUntilIdle()
            assertNotNull(vm.formulario.value.error)
        }
        assertEquals(0, repo.llamadas)
        repo.invalido = true
        vm.editar(importe = "100.00"); val clave = vm.formulario.value.clave
        vm.guardar(); advanceUntilIdle()
        assertTrue(vm.formulario.value.editable)
        assertNotNull(vm.formulario.value.error)
        repo.invalido = false
        vm.editar(importe = "50.00")
        assertNotEquals(clave, vm.formulario.value.clave)
        vm.guardar(); advanceUntilIdle()
        assertEquals(1, repo.registrados.size)
    }

    @Test fun creditoNoAceptaExcedenteYDescartarNoRegistraNada() = runTest {
        val repo = Falso(); val vm = DeudasViewModel(repo, SavedStateHandle())
        vm.abrir(1); vm.editar(importe = "20.00", excedente = true)
        vm.editar(origen = OrigenAbono.SALDO_A_FAVOR)
        assertFalse(vm.formulario.value.excedente)
        vm.cerrar(); assertTrue(vm.formulario.value.descartar)
        vm.seguirEditando(); assertEquals("20.00", vm.formulario.value.importe)
        vm.cerrar(); vm.descartar()
        assertFalse(vm.formulario.value.abierto)
        assertEquals(0, repo.llamadas)
        vm.abrir(2)
        assertEquals("", vm.formulario.value.importe)
    }

    @Test fun errorDeCuentasSePuedeReintentarSinEscribir() = runTest {
        val repo = Falso().apply { falloLectura = true }
        val vm = DeudasViewModel(repo, SavedStateHandle())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect() }
        runCurrent()
        assertNotNull(vm.estado.value.error)
        repo.falloLectura = false
        vm.reintentarLectura(); runCurrent()
        assertNull(vm.estado.value.error)
        assertFalse(vm.estado.value.cargando)
        assertEquals(0, repo.llamadas)
    }
}
