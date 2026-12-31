package me.haroldmartin.risoclock

/** The pages that open over the tabs, each with the page Back leads to. */
internal enum class Route(val parent: Route? = null) {
    Main,
    Desk(Main),
    Faces(Main),
    AddCities(Main),
    Here(Main),
    Access(Main),
    Settings(Main),
    Home(Settings),
    TimerSound(Settings),
    About(Settings),
}
