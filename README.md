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
- **Gestor de señales y puesto de mando:** conecta por cable las señales de una sección a un gestor y maneja sus itinerarios, a mano o en automático, desde un plano esquemático como el de un CTC: secciones iguales, vías en óvalo cortadas y estiradas, y cada tren en el cantón que ocupa. Al tocar un tren salen su horario y sus datos. También sale en monitores de CC:Tweaked.
- **Radio tren-tierra:** el plano solo conoce la velocidad de un tren si este lleva antena de radio y hay una antena de vía unida al gestor a 128 bloques o menos; un medidor de cobertura de mano te dice dónde llega. En el EVC se aíslan por separado la protección de señales y el control de velocidad.
- **Secciones lejanas por radio:** las antenas de vía se hablan entre ellas en una frecuencia de dos objetos, como los enlaces de redstone de Create, hasta a 128 bloques y haciendo de repetidor. Las señales cableadas a una antena lejana pertenecen al gestor de otra antena, que dibuja toda la zona en su plano. Un concentrador de señales junta los cables de varias señales en uno solo.
- **Vía ferroviaria:** una vía compatible con la de Create y con Loconautics, con carril de patín, alma y cabeza, y traviesas que toman el aspecto de cualquier bloque con un clic, como un copycat.
- **Curvas amplias y cuestas largas:** la vía ferroviaria usa todo el hueco entre los dos clics, hasta 128 bloques, en vez de la curva o la cuesta más corta, y traza las curvas en S más redondas que las de Create. Las rampas de bloques a 45° entran y salen con una curva, y los cruces a nivel llevan sus huecos de pestaña.
- **Desvíos de verdad:** sobre esa vía, el motor de agujas dibuja el desvío entero: las agujas, que se mueven con él, el corazón con sus patas de liebre, los contracarriles y las traviesas largas. Donde no hay motor, el cambio de vía de Steam 'n' Rails hace lo mismo con su palanca.
- **Indicadores y mandos** de Loconautics para verlo y controlarlo todo desde la cabina.
- **Cables que cruzan portales:** cuando Loconautics lleva un tren al Nether, o lo reencarrila, los cables de Power Grid del tren viajan con él en vez de quedarse atrás o perderse.
- **Animaciones de Create (Ponder):** con la W pulsada sobre un objeto, quince escenas enseñan cómo se monta y cómo funciona cada cosa, en español y en inglés.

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
| Create: Loconautics | 0.1.5 beta | Opcional: los trenes que mueve. Hace falta la 0.1.5 o posterior |
| Sable | 2.0.5 | Opcional: lo necesita Loconautics |
| Steam 'n' Rails | 0.2.0 | Opcional: sus vías también valen |
| CC:Tweaked | 1.122.0 | Opcional: el plano de vías en sus monitores |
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
| `python tools/ponder/sets.py` | Vuelve a generar los escenarios de las animaciones (Ponder) |
| `python tools/ponder/lang.py` | Lleva los textos de las animaciones a los cuatro idiomas |

## Publicar una versión

Cada push a `main` se compila en GitHub Actions. Para sacar una release, cambia `mod_version` en `gradle.properties` y sube ese commit: el workflow compila el mod, crea la etiqueta `vX.Y.Z` y publica la release con el jar y la lista de commits desde la anterior. Los commits que no cambian la versión solo se compilan. Una versión con `alpha`, `beta` o `rc` sale como prerelease.

## Licencia

[MIT](LICENSE). No es un proyecto oficial de Create, Power Grid ni Loconautics.
