package com.cineviewfinder.app.domain.model

enum class AppThemeMode(val label: String) {
    DARK("Sombre (Tournage)"),
    LIGHT("Clair (Extérieur jour)"),
    SYSTEM("Système")
}

enum class GpsFormat(val label: String) {
    DMS("DMS (48°51'24\"N)"),
    DECIMAL("Décimal (48.8566)")
}

enum class ShotSize(val code: String, val label: String) {
    TGE("TGE", "Très Grand Ensemble"),
    GE("GE", "Grand Ensemble"),
    PE("PE", "Plan d'Ensemble"),
    PM("PM", "Plan Moyen"),
    PA("PA", "Plan Américain"),
    PR("PR", "Plan Rapproché"),
    GP("GP", "Gros Plan"),
    TGP("TGP", "Très Gros Plan"),
    INSERT("INS", "Insert / Détail");

    companion object {
        fun fromNameOrDefault(name: String): ShotSize =
            entries.firstOrNull { it.name == name } ?: PM
    }
}

enum class CameraMovement(val label: String) {
    FIXE("Fixe / Trépied"),
    PANORAMIQUE("Panoramique"),
    TILT("Tilt (Vertical)"),
    TRAVELLING("Travelling"),
    STEADICAM("Steadicam / Gimbal"),
    EPAULE("Épaule / Caméra portée"),
    GRUE("Grue / Jib"),
    DRONE("Drone"),
    ZOOM("Zoom optique");

    companion object {
        fun fromNameOrDefault(name: String): CameraMovement =
            entries.firstOrNull { it.name == name } ?: FIXE
    }
}

enum class SimulatedFocalLength(val focalMm: Int?, val label: String) {
    NATIVE(null, "Natif"),
    MM_24(24, "24mm"),
    MM_35(35, "35mm"),
    MM_50(50, "50mm"),
    MM_85(85, "85mm"),
    MM_135(135, "135mm")
}

enum class EvSource(val label: String) {
    CAMERA("Caméra (EXIF)"),
    LUX("Capteur Lux"),
    MANUAL("Manuel"),
    NONE("Indisponible")
}
