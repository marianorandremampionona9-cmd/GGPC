import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
    id("org.jetbrains.compose") version "1.8.2"
    id("com.google.devtools.ksp") version "2.1.21-2.0.2"
}

// Version du logiciel de bureau. Windows exige un premier chiffre >= 1 pour un installateur.
// Garder la même valeur dans AppInfo.kt.
val appVersion = "1.7.0"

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

    testImplementation("junit:junit:4.13.2")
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
            modules("java.sql", "jdk.unsupported")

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
