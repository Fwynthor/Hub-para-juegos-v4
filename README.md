# Hub de Toques

App de Android que dibuja **1 joystick + 10 botones** encima de cualquier juego. Al tocar un control, la app simula un toque en la zona que marcaste (servicio de accesibilidad + `dispatchGesture`).

- Tamaño ajustable por control (y alcance del joystick)
- Cada control se arrastra a cualquier lugar; su cruz amarilla marca dónde se toca en el juego
- Botones con modo "mantener apoyado", activar/desactivar cada control, transparencia global
- Disposición guardada por separado en vertical y horizontal
- Joystick y botones funcionan a la vez

## Compilar el APK (sin instalar nada)

1. Creá un repositorio nuevo en GitHub (gratis) y subí **todo el contenido de esta carpeta**, incluida la carpeta oculta `.github`.
2. Entrá a la pestaña **Actions**. El workflow "Compilar APK" corre solo al subir los archivos (o con "Run workflow").
3. Cuando termine (unos minutos), abrí la ejecución y descargá **HubDeToques-APK** en la sección Artifacts. Adentro está `app-debug.apk`.

Alternativa: abrir la carpeta en Android Studio y usar Build > Build APK.

## Instalar y activar

1. Instalá el APK (permití "instalar apps desconocidas" para tu navegador o gestor de archivos).
2. Abrí **Hub de Toques** y tocá "Activar el servicio" > Hub de Toques > activar.
3. Android 13+: si el interruptor está gris, andá a Ajustes > Apps > Hub de Toques > menú ⋮ > **Permitir ajustes restringidos**, y volvé a intentar.

## Uso

- **Burbuja azul**: toque = mostrar/ocultar controles, mantener = modo edición, arrastrar = mover.
- **Modo edición**: arrastrá cada control, arrastrá su cruz a la zona del juego, ajustá el panel y tocá **Guardar**. El botón ⇅ sube o baja el panel.
- Poné las cruces **lejos** de los controles: un toque simulado sobre un control lo recibe el control, no el juego.

## Limitaciones

- Los toques simulados tienen algo de latencia (~50 ms por ciclo).
- Algunos juegos ignoran los toques simulados o detectan el servicio; en juegos online competitivos puede haber sanciones.
- Con la pantalla en una orientación distinta, la disposición se guarda aparte.
- El servicio no pide eventos de accesibilidad: no lee el contenido de la pantalla.
