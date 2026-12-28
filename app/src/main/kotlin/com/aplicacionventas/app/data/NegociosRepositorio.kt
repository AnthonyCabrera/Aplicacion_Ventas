package com.aplicacionventas.app.data

import android.content.Context
import androidx.room.Room
import com.aplicacionventas.app.data.local.VentasDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Negocio(val id: String, val nombre: String)
data class RegistroNegocios(val negocios: List<Negocio>, val activo: String)

/** El negocio original sigue usando ventas.db; nunca se mueve ni se borra esa base. */
@Singleton
class NegociosRepositorio @Inject constructor(@param:ApplicationContext private val contexto: Context) {
    private val mutex = Mutex()
    private val bases = mutableMapOf<String, VentasDatabase>()
    private var registro: RegistroNegocios? = null

    suspend fun cargar(): RegistroNegocios = withContext(Dispatchers.IO) {
        mutex.withLock {
            registro ?: run {
                val prefs = contexto.getSharedPreferences("negocios", Context.MODE_PRIVATE)
                val texto = prefs.getString("registro", null)
                val resultado = if (texto == null) RegistroNegocios(listOf(Negocio("principal", "Mi negocio")), "principal")
                else {
                    val json = JSONObject(texto)
                    val lista = json.getJSONArray("negocios")
                    val negocios = (0 until lista.length()).map {
                        val item = lista.getJSONObject(it)
                        Negocio(item.getString("id"), item.getString("nombre"))
                    }
                    require(negocios.isNotEmpty() && negocios.map { it.id }.distinct().size == negocios.size)
                    require(negocios.any { it.id == "principal" })
                    negocios.forEach { validarId(it.id); require(it.nombre.isNotBlank()) }
                    RegistroNegocios(negocios, json.getString("activo")).also { r ->
                        require(negocios.any { it.id == r.activo })
                    }
                }
                persistir(resultado)
                registro = resultado
                resultado
            }
        }
    }

    suspend fun cambiar(id: String): RegistroNegocios = modificar { r ->
        require(r.negocios.any { it.id == id })
        r.copy(activo = id)
    }

    suspend fun crear(nombre: String): RegistroNegocios = modificar { r ->
        val limpio = validarNombre(nombre, r.negocios)
        val nuevo = Negocio(UUID.randomUUID().toString(), limpio)
        r.copy(negocios = r.negocios + nuevo, activo = nuevo.id)
    }

    suspend fun renombrar(id: String, nombre: String): RegistroNegocios = modificar { r ->
        require(r.negocios.any { it.id == id })
        val limpio = validarNombre(nombre, r.negocios.filterNot { it.id == id })
        r.copy(negocios = r.negocios.map { if (it.id == id) it.copy(nombre = limpio) else it })
    }

    private suspend fun modificar(cambio: (RegistroNegocios) -> RegistroNegocios) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val nuevo = cambio(checkNotNull(registro))
            persistir(nuevo)
            registro = nuevo
            nuevo
        }
    }

    private fun persistir(r: RegistroNegocios) {
        val lista = JSONArray()
        r.negocios.forEach { lista.put(JSONObject().put("id", it.id).put("nombre", it.nombre)) }
        val texto = JSONObject().put("activo", r.activo).put("negocios", lista).toString()
        check(contexto.getSharedPreferences("negocios", Context.MODE_PRIVATE).edit()
            .putString("registro", texto).commit()) { "No se pudo guardar el negocio." }
    }

    private fun validarNombre(nombre: String, otros: List<Negocio>): String {
        val limpio = nombre.trim()
        require(limpio.isNotEmpty() && limpio.length <= 60) { "Usa un nombre de 1 a 60 caracteres." }
        require(otros.none { it.nombre.equals(limpio, ignoreCase = true) }) { "Ese nombre ya existe." }
        return limpio
    }

    private fun validarId(id: String) {
        require(id == "principal" || UUID.fromString(id).toString() == id)
    }

    @Synchronized
    fun base(id: String): VentasDatabase {
        validarId(id)
        return bases.getOrPut(id) {
            Room.databaseBuilder(contexto, VentasDatabase::class.java,
                if (id == "principal") "ventas.db" else "ventas_$id.db").build()
        }
    }
}
