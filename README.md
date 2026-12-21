# Create: Power Grid Catenary

Trenes eléctricos de verdad para [Create: Power Grid](https://modrinth.com/mod/power-grid): catenaria, pantógrafo y tercer raíl que forman parte del mismo circuito que el resto de tu red. La corriente sale de la subestación, llega al motor por el hilo o el raíl y vuelve por la vía, con sus caídas de tensión.

*Overhead lines, pantographs and third rails for Minecraft trains, solved as part of the Create: Power Grid circuit. The guide is in Spanish; the mod itself is in English and Spanish.*

![Tren bajo la catenaria](docs/img/tren.png)

## Qué añade

- **Catenaria:** ménsulas, cable con péndolas y doble hilo, y zigzag. De cobre, o de hierro negro con ménsulas oscuras.
- **Catenaria rígida** para túneles, colgada del techo.
- **Pantógrafo** de un brazo o de rombo, en 16 colores, que sigue el hilo y se pliega.
- **Tercer raíl** que se coloca con dos clics y sigue curvas, cuestas y desvíos, con un patín para el tren.
- **Retorno por los raíles** con su resistencia.
- **Transformador de techo** con las vueltas que tú elijas.
- **Luces de tren** de colores, y **mangueras** para pasar la corriente de un vagón a otro.
- **Señalización ETCS (primera fase):** señales luminosas con corriente, LEU, balizas fijas y conmutables, y cable de control.
- **Desvíos y ETCS a bordo:** motor de agujas con enclavamiento e indicador de dirección, señales de velocidad fijas y dinámicas, y antena, EVC y pantalla de cabina con curvas de frenado tipo LZB. Cada jugador elige km/h, mph o bloques por segundo.
- **Indicadores y mandos** de Loconautics para verlo y controlarlo todo desde la cabina.

| | |
|---|---|
| ![Tercer raíl](docs/img/tercer_rail.png) | ![Pantógrafo](docs/img/pantografo.png) |
| ![Faro](docs/img/faro_tren.png) | ![Transformador](docs/img/transformador_techo.png) |

La guía completa, con recetas, montaje y las leyes eléctricas que se ven en cada sitio, está en [docs/GUIA.md](docs/GUIA.md).

## Requisitos

Minecraft 1.21.1 con NeoForge 21.1.

| Mod | Probado con | |
|---|---|---|
| Create | 6.0.10 | Obligatorio |
| Create: Power Grid | 0.6.2 | Obligatorio |
| Create: Loconautics | 0.1.4 beta | Opcional: los trenes que mueve |
| Sable | 2.0.5 | Opcional: lo necesita Loconautics |
| Steam 'n' Rails | 0.2.0 | Opcional: sus vías también valen |
| LambDynamicLights | 4.8.11 | Opcional: haces de luz de los faros |

Si juegas en servidor, el mod va en el servidor y en el cliente.

## Compilar

Hace falta Java 21. Los mods en los que se apoya no se incluyen aquí: descárgalos de sus páginas oficiales.

1. Descarga de Modrinth las versiones exactas de los mods en los que se apoya. El script comprueba cada archivo:

```
python tools/fetch_dependencies.py
```

2. Compila:

```
./gradlew build
```

El mod queda en `build/libs`. Otras tareas útiles:

| Orden | Qué hace |
|---|---|
| `./gradlew runGameTestServer` | Pasa las pruebas |
| `./gradlew runClient -Pdemo=thirdplay` | Abre un mundo con un tren ya montado sobre tercer raíl |
| `python tools/generate_resources.py` | Vuelve a generar modelos, texturas, recetas y traducciones |

## Publicar una versión

Cada push a `main` se compila en GitHub Actions. Para sacar una release, cambia `mod_version` en `gradle.properties` y sube ese commit: el workflow compila el mod, crea la etiqueta `vX.Y.Z` y publica la release con el jar y la lista de commits desde la anterior. Los commits que no cambian la versión solo se compilan. Una versión con `alpha`, `beta` o `rc` sale como prerelease.

## Licencia

[MIT](LICENSE). No es un proyecto oficial de Create, Power Grid ni Loconautics.
