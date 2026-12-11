package app.petpoints

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * App entry point
 *
 * `@HiltAndroidApp` makes Hilt generate the dependency graph for the
 * whole app, every `@Inject` and `@HiltViewModel` hangs off it
 */
@HiltAndroidApp
class PetPointsApplication : Application()