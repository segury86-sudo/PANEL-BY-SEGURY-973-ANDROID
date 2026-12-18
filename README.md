# Panel By Segury-973 — Android

Proyecto Android nativo con interfaz WebView local y puente Kotlin.

## Requisitos
- Android Studio compatible con Android Gradle Plugin 8.7.3.
- JDK 17.
- SDK Android 35.
- Gradle Wrapper generado o instalado por Android Studio.

## Compilación
1. Abre la carpeta `PANEL_BY_SEGURY_973_ANDROID` en Android Studio.
2. Espera la sincronización de Gradle.
3. Selecciona **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. Android Studio mostrará la ubicación del APK generado.

## Alcance funcional
- Estado de Android, memoria y datos básicos del dispositivo.
- Conteo de núcleos disponibles para la aplicación; no representa uso porcentual de CPU.
- Interfaces de red locales visibles para la aplicación.
- Sección de procesos con limitación explícita por el aislamiento de Android.
- Checklist manual de auditoría.
- SHA-256 y Base64 (Base64 no es cifrado).
- Terminal interna con comandos permitidos; no ejecuta shell arbitrario.
- Exportación de informe JSON mediante el selector de documentos de Android.

## Seguridad y límites
- El contenido web se carga desde `android_asset`.
- La navegación externa se bloquea dentro del WebView.
- El acceso desde URLs file:// hacia otros archivos y orígenes está desactivado.
- No se solicita permiso de Internet ni permisos de almacenamiento amplios.
- Android no permite enumerar libremente los procesos de otras aplicaciones.
- Los datos de interfaces pueden incluir direcciones IP locales; trata los informes como información del dispositivo.

La configuración de compilación debe verificarse en Android Studio antes de distribuir el APK. Este paquete contiene el código fuente; no incluye un APK compilado.
