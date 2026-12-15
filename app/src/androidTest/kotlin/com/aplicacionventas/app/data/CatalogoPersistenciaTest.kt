package com.aplicacionventas.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aplicacionventas.app.data.local.VentasDatabase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class CatalogoPersistenciaTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Before fun preparar() { hilt.inject() }

    @Test fun sqliteRealConservaCatalogoTrasReabrir() = runBlocking {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val nombre = "catalogo-instrumentado-${UUID.randomUUID()}.db"
        var base: VentasDatabase? = null
        try {
            base = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            val repo = RepositorioCatalogoRoom(base)
            val p = repo.guardarProducto(0L, "Agenda", 1001L, 2050L)
            val a = repo.guardarCliente(0L, "Ana", "")
            val b = repo.guardarCliente(0L, "Ana", "555")
            repo.cambiarActivo(p, false)
            repo.guardarProducto(p, "Agenda azul", 1200L, 2200L)
            base.close()
            base = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            val reabierto = RepositorioCatalogoRoom(base)
            val producto = reabierto.observarProductos().first().single()
            assertEquals(p, producto.id)
            assertEquals("Agenda azul", producto.nombre)
            assertEquals(1200L, producto.costoCompraCentavos)
            assertEquals(2200L, producto.precioVentaCentavos)
            assertFalse(producto.activo)
            val clientes = reabierto.observarClientes().first().associateBy { it.id }
            assertNotEquals(a, b)
            assertEquals("", clientes.getValue(a).telefono)
            assertEquals("555", clientes.getValue(b).telefono)
        } finally {
            base?.close()
            contexto.deleteDatabase(nombre)
        }
    }
}
