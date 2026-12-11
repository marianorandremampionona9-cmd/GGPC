import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
    id("org.jetbrains.compose") version "1.9.1"
    id("com.google.devtools.ksp") version "2.1.21-2.0.2"
}

// Version du logiciel de bureau. Windows exige un premier chiffre >= 1 pour un installateur.
// Garder la même valeur dans AppInfo.kt.
val appVersion = "1.9.4"

group = "mg.madagestion"
version = appVersion

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

ksp {
    // Schéma de la base exporté à chaque version (sert aux futures migrations)
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")

    // Base de données : Room (même code que la version Android) avec SQLite embarqué
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.sqlite:sqlite-bundled:2.5.2")
    ksp("androidx.room:room-compiler:2.7.2")

    // Lecture de la réponse GitHub (vérification de mise à jour)
    implementation("org.json:json:20250107")

    testImplementation("junit:junit:4.13.2")
}

// Identifiant de mesure Google Analytics (public) et clé d'API (secret GitHub GA_API_SECRET) : écrits dans une ressource à la fabrication.
// Sans clé (compilation locale), les statistiques sont simplement désactivées.
val generatedAnalytics = layout.buildDirectory.dir("generated/analytics")
val generateAnalyticsConfig by tasks.registering {
    val secret = providers.environmentVariable("GA_API_SECRET").orElse("")
    inputs.property("secret", secret)
    outputs.dir(generatedAnalytics)
    doLast {
        val dir = generatedAnalytics.get().asFile
        dir.mkdirs()
        File(dir, "analytics.properties").writeText("measurementId=G-BSX4FXY8BF\napiSecret=${secret.get()}\n")
    }
}
tasks.named<ProcessResources>("processResources") {
    dependsOn(generateAnalyticsConfig)
    from(generatedAnalytics)
}

compose.desktop {
    application {
        mainClass = "mg.madagestion.MainKt"
        jvmArgs += listOf("-Xmx768m", "-Dfile.encoding=UTF-8")

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "MadaGestion"
            packageVersion = appVersion
            description = "MadaGestion : gestion et comptabilité pour PME malgaches"
            vendor = "MadaGestion"
            // Tous les modules Java : évite qu'un module manquant dans le logiciel empaqueté empêche l'ouverture de la base.
            includeAllModules = true

            windows {
                iconFile.set(project.file("icons/app.ico"))
                menuGroup = "MadaGestion"
                shortcut = true
                dirChooser = true
                // Installation pour l'utilisateur courant : pas besoin de droits administrateur
                perUserInstall = true
                // Ne jamais changer : permet à une nouvelle version de remplacer l'ancienne
                upgradeUuid = "b9b7c5e2-6f6d-4a4e-9d8f-3c1f2a7e5d10"
            }
        }
    }
}
