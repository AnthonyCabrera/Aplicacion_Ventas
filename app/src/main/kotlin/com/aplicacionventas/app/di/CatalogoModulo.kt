package com.aplicacionventas.app.di

import android.content.Context
import com.aplicacionventas.app.data.NegociosRepositorio
import com.aplicacionventas.app.data.CatalogoRepositorio
import com.aplicacionventas.app.data.RepositorioCatalogoRoom
import com.aplicacionventas.app.data.local.VentasDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CatalogoModulo {
    @Provides
    fun proporcionarExportacion(base: VentasDatabase, @ApplicationContext contexto: Context, reloj: java.time.Clock) =
        com.aplicacionventas.app.data.exportacion.ExportacionRepositorio(base, contexto, reloj)

    @Provides
    @Singleton
    fun proporcionarReloj(): java.time.Clock = java.time.Clock.systemUTC()

    @Provides
    @Singleton
    fun proporcionarResumen(deudas: com.aplicacionventas.app.data.DeudasRepositorio):
        com.aplicacionventas.app.data.ResumenRepositorio =
        com.aplicacionventas.app.data.ResumenRepositorioCuentas(deudas)

    @Provides
    @Singleton
    fun proporcionarDeudas(base: VentasDatabase): com.aplicacionventas.app.data.DeudasRepositorio =
        com.aplicacionventas.app.data.DeudasRepositorioRoom(base)

    @Provides
    @Singleton
    fun proporcionarHistorial(base: VentasDatabase): com.aplicacionventas.app.data.HistorialRepositorio =
        com.aplicacionventas.app.data.HistorialRepositorioRoom(base)

    @Provides
    @Singleton
    fun proporcionarVentas(base: VentasDatabase): com.aplicacionventas.app.data.VentasRepositorio =
        com.aplicacionventas.app.data.VentasRepositorioRoom(base)

    @Provides
    @Singleton
    fun proporcionarBase(negocios: NegociosRepositorio): VentasDatabase = negocios.base("principal")

    @Provides
    @Singleton
    fun proporcionarRepositorio(base: VentasDatabase): CatalogoRepositorio = RepositorioCatalogoRoom(base)
}
