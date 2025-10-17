package com.example.galeriafotos

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object FotoRepository {
    private const val PREFS_NAME = "fotos_prefs"
    private const val KEY_FOTOS = "fotos"

    fun guardarFotos(context: Context, fotos: List<Foto>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val json = Gson().toJson(fotos)
        editor.putString(KEY_FOTOS, json)
        editor.apply()
    }

    fun cargarFotos(context: Context): List<Foto> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_FOTOS, null)
        return if (json != null) {
            val type = object : TypeToken<List<Foto>>() {}.type
            Gson().fromJson(json, type)
        } else {
            emptyList()
        }
    }
}

