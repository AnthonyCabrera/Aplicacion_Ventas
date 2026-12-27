package com.aplicacionventas.app.data.exportacion

import Dinero
import com.aplicacionventas.app.data.*
import com.aplicacionventas.app.data.local.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class InstantaneaExportacion(
    val productos: List<ProductoEntidad>,
    val clientes: List<ClienteEntidad>,
    val ventas: List<VentaEntidad>,
    val detalles: List<DetalleVentaEntidad>,
    val pagos: List<PagoEntidad>,
    val movimientos: List<MovimientoCuentaEntidad>,
    val capturada: Instant
) {
    val registros: Int get() = productos.size + clientes.size + ventas.size +
        detalles.size + pagos.size + movimientos.size
}

/** Todos los valores se escriben como texto: incluso Long.MAX_VALUE mantiene cada dígito. */
fun InstantaneaExportacion.hojas(origen: String, exportacion: String, fecha: LocalDate, zona: ZoneId,
    negocioId: String = "principal", negocioNombre: String = "Mi negocio"): List<HojaXlsx> {
    val detallesPorVenta = detalles.groupBy { it.ventaId }
    val pagosPorVenta = pagos.groupBy { it.ventaId }
    val historial = ventas.map {
        VentaCompleta(it, detallesPorVenta[it.id].orEmpty(), pagosPorVenta[it.id].orEmpty()).alHistorial()
    }
    val ventasPorCliente = historial.groupBy { it.registro.venta.clienteId }
    val movimientosPorCliente = movimientos.groupBy { it.clienteId }
    val cuentas = clientes.map { cliente ->
        val ventasCliente = ventasPorCliente[cliente.id].orEmpty()
        val movimientosCliente = movimientosPorCliente[cliente.id].orEmpty()
        val credito = movimientosCliente.fold(0L) { saldo, movimiento ->
            Dinero.sumarCentavos(saldo, movimiento.variacionCreditoCentavos).also {
                require(it >= 0) { "Hay un saldo a favor inconsistente." }
            }
        }
        CuentaCliente(cliente, ventasCliente, movimientosCliente,
            ventasCliente.fold(0L) { deuda, venta -> Dinero.sumarCentavos(deuda, venta.pendiente) }, credito)
    }
    val resumen = calcularResumen(cuentas, fecha, zona)
    fun fila(vararg valores: Any) = valores.map { it.toString() }
    fun dinero(centavos: Long) = Dinero.centavosATexto(centavos)
    fun instante(millis: Long) = Instant.ofEpochMilli(millis).toString()
    val indicadores = listOf(
        "vendido" to resumen.vendido,
        "ganancia_bruta" to resumen.gananciaBruta,
        "pagos_en_dinero" to resumen.pagosEnDinero,
        "excedentes_recibidos" to resumen.excedentesRecibidos,
        "cobrado" to resumen.cobrado,
        "credito_aplicado" to resumen.creditoAplicado,
        "pendiente_actual_ventas_del_dia" to resumen.pendienteActualVentasDelDia,
        "deuda_total_actual" to resumen.deudaTotalActual
    )
    return listOf(
        HojaXlsx("Metadatos", listOf("clave", "valor"), sequenceOf(
            fila("esquema_intercambio", "2"),
            fila("negocio_id", negocioId),
            fila("negocio_nombre", negocioNombre),
            fila("version_room", "3"),
            fila("origen_instalacion", origen),
            fila("exportacion_id", exportacion),
            fila("capturada_utc", capturada),
            fila("zona_resumen", zona.id),
            fila("fecha_resumen", fecha),
            fila("registros_tablas", registros),
            fila("moneda", "MXN"),
            fila("importes", "Columnas *_centavos: enteros exactos como texto. *_MXN: pesos decimales como texto."),
            fila("identidad", "Los IDs locales se interpretan junto con origen_instalacion; no identificar por nombre."),
            fila("fechas", "*_utc es ISO 8601 UTC; *_epoch_millis conserva el entero original."),
            fila("alcance", "Tablas del negocio indicado; solo Resumen se limita a fecha_resumen."),
            fila("saldos", "Deuda, credito y pendientes son actuales en la captura, no saldos al cierre del dia."),
            fila("restauracion", "Exportacion para consulta. No hay importacion ni restauracion implementadas.")
        )),
        HojaXlsx("Productos", listOf("id", "nombre", "costo_compra_centavos", "precio_venta_centavos",
            "activo", "costo_compra_MXN", "precio_venta_MXN"), productos.asSequence().map {
            fila(it.id, it.nombre, it.costoCompraCentavos, it.precioVentaCentavos, it.activo,
                dinero(it.costoCompraCentavos), dinero(it.precioVentaCentavos))
        }),
        HojaXlsx("Clientes", listOf("id", "nombre", "telefono", "deuda_actual_centavos",
            "credito_actual_centavos", "deuda_actual_MXN", "credito_actual_MXN"), cuentas.asSequence().map {
            fila(it.cliente.id, it.cliente.nombre, it.cliente.telefono, it.deuda, it.credito,
                dinero(it.deuda), dinero(it.credito))
        }),
        HojaXlsx("Ventas", listOf("id", "solicitud", "nombre", "cliente_id", "cliente_nombre",
            "fecha_epoch_millis", "fecha_utc", "total_centavos", "costo_centavos",
            "ganancia_bruta_centavos", "pagado_actual_centavos", "pendiente_actual_centavos",
            "total_MXN", "costo_MXN", "ganancia_bruta_MXN", "pagado_actual_MXN", "pendiente_actual_MXN"),
            historial.asSequence().map { h ->
                val v = h.registro.venta
                fila(v.id, v.solicitud, v.nombre, v.clienteId, v.clienteNombre, v.fechaEpochMillis,
                    instante(v.fechaEpochMillis), h.total, h.costo, h.ganancia, h.pagado, h.pendiente,
                    dinero(h.total), dinero(h.costo), dinero(h.ganancia), dinero(h.pagado), dinero(h.pendiente))
            }),
        HojaXlsx("Detalles", listOf("id", "venta_id", "producto_id", "nombre", "cantidad",
            "costo_centavos", "precio_centavos", "costo_MXN", "precio_MXN"), detalles.asSequence().map {
            fila(it.id, it.ventaId, it.productoId, it.nombre, it.cantidad, it.costoCentavos,
                it.precioCentavos, dinero(it.costoCentavos), dinero(it.precioCentavos))
        }),
        HojaXlsx("Pagos", listOf("id", "venta_id", "importe_centavos", "fecha_epoch_millis",
            "fecha_utc", "origen", "importe_MXN"), pagos.asSequence().map {
            fila(it.id, it.ventaId, it.importeCentavos, it.fechaEpochMillis,
                instante(it.fechaEpochMillis), it.origen, dinero(it.importeCentavos))
        }),
        HojaXlsx("Movimientos", listOf("id", "solicitud", "cliente_id", "venta_id", "origen",
            "importe_centavos", "guardar_excedente", "aplicado_centavos", "variacion_credito_centavos",
            "credito_posterior_centavos", "pendiente_posterior_centavos", "fecha_epoch_millis", "fecha_utc",
            "importe_MXN", "aplicado_MXN", "variacion_credito_MXN", "credito_posterior_MXN", "pendiente_posterior_MXN"),
            movimientos.asSequence().map {
                fila(it.id, it.solicitud, it.clienteId, it.ventaId, it.origen, it.importeCentavos,
                    it.guardarExcedente, it.aplicadoCentavos, it.variacionCreditoCentavos,
                    it.creditoPosteriorCentavos, it.pendientePosteriorCentavos, it.fechaEpochMillis,
                    instante(it.fechaEpochMillis), dinero(it.importeCentavos), dinero(it.aplicadoCentavos),
                    dinero(it.variacionCreditoCentavos), dinero(it.creditoPosteriorCentavos),
                    dinero(it.pendientePosteriorCentavos))
            }),
        HojaXlsx("Resumen", listOf("fecha", "zona", "numero_ventas", "indicador", "importe_centavos", "importe_MXN"),
            indicadores.asSequence().map { (nombre, valor) ->
                fila(fecha, zona.id, resumen.numeroVentas, nombre, valor, dinero(valor))
            })
    )
}
