package vn.noteri

import android.content.Context

/** Owns app-wide singletons (db, repositories, stores). Filled in by later phases; no DI framework. */
class AppContainer(val context: Context)
