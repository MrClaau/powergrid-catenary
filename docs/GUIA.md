# Catenaria de Power Grid 0.16.0

Minecraft 1.21.1, NeoForge, Power Grid 0.6.2, Create 6.0.x.

## Instalar

Cierra el juego, quita la versión anterior de la carpeta `mods` y copia `powergrid_catenary-0.11.2.jar`. Lo que ya tengas colocado se queda como está. Haz antes una copia de tu mundo. Si juegas en servidor, va en el servidor y en el cliente.

## Las piezas

| Pieza | Dónde va | Receta |
|---|---|---|
| **Cable de catenaria** | Entre ménsulas: sustentador, péndolas y dos hilos de contacto | 3 cables de cobre, 1 pepita de cobre, 3 hilos de contacto → 3 |
| **Cable de catenaria de hierro** | Igual que el de cobre, pero negro. Conduce 4 veces peor y aguanta 400 A | 6 chapas de hierro, 1 pepita de hierro en el centro → 3 |
| **Ménsula de catenaria oscura** | La misma ménsula pintada de oscuro, con aisladores marrones | Ménsula + tinte negro |
| **Soporte de catenaria rígida** | Colgado del techo de un túnel, girado a lo largo de la vía | Chapa de hierro, aleación de andesita y conector pesado en columna → 2 |
| **Catenaria rígida** | Entre soportes, hasta 12 bloques: viga negra como un raíl del revés | 3 chapas de hierro sobre 3 hilos de contacto → 3 |
| **Ménsula de catenaria** | En el lateral del poste, hasta 3,5 bloques de la vía | 2 conectores pesados, 3 chapas de hierro → 2 |
| Hilo de contacto | La versión sencilla, de un solo hilo, entre conectores | 6 cables de cobre → 2 |
| Pantógrafo | En el techo del tren | 2 carbones, chapa y lingote de hierro, 2 aleaciones de andesita, conector pesado |
| **Pantógrafo de rombo** | Igual que el otro: funciona igual, solo cambia la forma | Como el pantógrafo, pero con 2 lingotes de hierro, uno a cada lado del centro |
| **Transformador de techo** | En el techo, entre el pantógrafo y el motor | 2 conectores pesados, hélice de Create, 3 núcleos de transformador, 3 chapas de hierro |
| **Tercer raíl** | En el suelo, pegado a la vía | 3 lingotes de hierro / ladrillo, chapa de hierro, ladrillo → 12 |
| **Patín de tercer raíl** | En el lateral bajo del tren | Conector pesado, aleación de andesita / lingote de hierro, chapa de hierro |
| Contacto de retorno por raíl | Bajo el tren, hasta 3 bloques por encima de la vía | Aleación de andesita, conector pesado, chapa de cobre |
| Conexión a raíl | En el suelo, junto a la vía (hasta 2 bloques del centro) | Conector pesado, chapa de hierro |
| **Manguera entre vagones** | En la pared del extremo de cada vagón, junto al knuckle | Chapa, *cord* de cobre, chapa / conector pesado debajo en el centro → 2 |

**Pantógrafo de rombo.** El clásico de dos brazos, uno hacia delante y otro hacia atrás, que forman un rombo. Sube y baja, toca el hilo y se maneja exactamente igual que el de un brazo. Al plegarse los codos salen unos 2 bloques hacia delante y hacia atrás.

![Pantógrafo de rombo](img/pantografo_rombo.png)

**Colores del pantógrafo.** Los dos se fabrican en blanco. En la mesa de trabajo, un pantógrafo más un tinte da cualquiera de los 16 colores. Si ya está puesto, haz clic derecho con el tinte, que se gasta. La banda que toca el hilo es plana hasta 1 bloque a cada lado del centro, y después bajan las puntas.

![Colores del pantógrafo](img/pantografo_colores.png)

## El circuito

    subestación (+) ── ménsula ── catenaria ── pantógrafo ── motor
    subestación (−) ── conexión a raíl ── raíl ────── contacto de retorno ── motor

Con tercer raíl es lo mismo: el poste hace de ménsula, el raíl de catenaria y el patín de pantógrafo.

## Montarlo

1. Levanta **postes** al lado de la vía, cada 20 bloques más o menos (máximo 48 entre ménsulas). Si el poste es de **vigas metálicas** de Create, las dos vigas que tocan la ménsula (la de su altura y la de encima) sacan su brazo hasta ella y quedan unidas sin hueco.
2. Haz clic con la **ménsula** en el lado del poste que mira a la vía. Busca la vía y ajusta sola su alcance y su giro, también en curvas y diagonales. Para corregirla, **mantén clic derecho** sobre ella: en la mitad de arriba sale la barra del alcance (de 1 a 3,5 bloques) y en la de abajo la del giro (hasta 67,5° a cada lado).
3. Con el **cable de catenaria**, clic en una ménsula y clic en la siguiente. Vale cualquier punto de la ménsula. Los hilos de contacto tienen que quedar entre 0,75 y 3,75 bloques por encima de la base del pantógrafo; cuelgan 0,25 bloques por encima de la base de la ménsula.
4. Pon una **conexión a raíl** justo al lado de la vía y únela al negativo de la subestación. Con las gafas pone "Conectado a los raíles". Vale también al lado de una curva o en medio de un desvío.
5. En el tren: **pantógrafo** en el techo, mirando hacia donde avanza el tren. El codo sale hacia delante: deja libres los 2 bloques de delante, porque ahí se tumba el brazo al plegarse. Mejor encima de un bogie, donde menos se sale de la vía en las curvas. Pon también el **contacto de retorno** debajo.
6. Cablea pantógrafo → motor → contacto de retorno. El motor de Power Grid mueve con ejes el Bearing Axle de Loconautics.
7. Ensambla el tren. El pantógrafo sube solo. Clic derecho con la mano vacía lo baja o lo sube, y una señal de redstone lo mantiene bajado. **Mantén clic derecho** y sale un menú para elegir qué hace la señal: bajarlo o subirlo. También se puede llevar desde la cabina (mira *Mandos del panel*).

Con las gafas de ingeniero, el pantógrafo y el contacto de retorno muestran tensión y corriente.

### Estilos y túneles

**Catenaria de hierro.** Se monta igual que la de cobre y el pantógrafo la toca igual. El sustentador es negro y los hilos de contacto y las péndolas son de acero desnudo. Queda bien con la **ménsula oscura** (ménsula + tinte negro): tubos gris oscuro con aisladores de porcelana y herrajes galvanizados. El hierro conduce unas seis veces peor que el cobre; con alma de aleación de cobre se queda en unas cuatro: 0,0006 Ω por bloque frente a 0,00015, y aguanta 400 A en vez de 600. Para un ramal secundario va bien; en una línea larga y cargada notarás más caída de tensión.

![Cobre y hierro](img/catenarias.png)

![Ménsula normal y oscura](img/mensula_oscura.png)

**Catenaria rígida, para túneles.** En un túnel no cabe una catenaria colgante, así que se usa una viga negra de acero fija al techo, con forma de raíl puesto del revés, como en el metro de Madrid. El pantógrafo roza la cara de abajo, que se ve pulida.

![Catenaria rígida en un túnel](img/catenaria_rigida.png)

1. Pon un **soporte de catenaria rígida** (gris oscuro, como los del metro de Madrid) bajo el techo, encima de la vía, cada 12 bloques como mucho. Mira a lo largo de la vía al ponerlo. Solo se sostiene debajo de un bloque sólido.
2. Con la **catenaria rígida**, clic en un soporte y clic en el siguiente. No cuelga: va recta.
3. Alimenta cualquier soporte con un cable, como las ménsulas.

El hilo queda en la parte de abajo del soporte, así que pon el soporte con su base entre 0,75 y 3,75 bloques por encima del pantógrafo. Conduce muy bien (0,0001 Ω por bloque) y aguanta 1500 A, porque la viga tiene mucha más sección que un hilo. Puedes empalmarla con la catenaria normal en la boca del túnel: une la última ménsula con el primer soporte con un cable.

### El zigzag

En vía recta, cada ménsula lleva el hilo 25 cm a un lado del eje, y la siguiente al otro. En la realidad se hace para que el hilo no gaste siempre el mismo punto del pantógrafo.

![Zigzag](img/zigzag.png)

- **Ménsulas nuevas:** lo hacen solas, al lado contrario de la más cercana de la misma vía.
- **Línea ya montada:** clic derecho con la **llave inglesa de Create** en una ménsula. Cambia todas las que estén unidas a ella con cable de catenaria y cargadas en ese momento. Otro clic lo quita.
- **Curvas y desvíos:** las ménsulas se quedan centradas, porque ahí el cable ya va de lado a lado.

### Curvas, diagonales y desvíos

Los postes van en la cuadrícula, como siempre, y es la ménsula la que se gira hacia la vía. El cable va recto de ménsula a ménsula, como en la realidad, así que en las curvas hay que juntar los postes:

| Radio de la curva | Distancia máxima entre ménsulas |
|---|---|
| 7 (la más cerrada de Create) | 6 bloques |
| 15 | 8 bloques |
| 20 | 10 bloques |
| 30 | 12 bloques |

Pon los postes por el lado de fuera de la curva.

**En un desvío**, pon una ménsula justo antes de que las vías se separen y saca de ella **dos cables**: uno hacia la ménsula siguiente de la vía recta y otro hacia la primera de la desviada. El pantógrafo pasa solo al hilo de la vía que toma el tren. Cerca del desvío, donde las dos vías casi se tocan, la ménsula va a la más cercana a su poste.

### El tercer raíl

![Tren sobre el tercer raíl](img/tercer_rail.png)

La otra forma de alimentar un tren, como en muchos metros. Sustituye a la catenaria; el retorno por los raíles de rodadura sigue haciendo falta.

**Colocarlo**

1. Con el **tercer raíl** en la mano, haz clic en el suelo al lado de la vía (o en la propia vía, por el lado que quieras).
2. Ve hasta donde quieras que acabe. En verde ves por dónde irá, dónde van los postes, cuántos raíles gasta y cuántos cortes tiene.
3. Segundo clic. Sale uno por bloque, hasta 128 de una vez. Agachado + clic derecho cancela.

- **Sigue la vía solo**: rectas, curvas, diagonales, cuestas y desvíos. Si hay dos caminos, va hacia donde haces el segundo clic, sin dar la vuelta.
- **En un desvío se corta** donde pasa la otra vía, y también si hay un bloque en medio. Debajo de ese corte va un cable enterrado, así que la corriente sigue. Las puntas bajan en rampa para que el patín suba sin golpe.
- **Los postes** salen solos cada 20 bloques. Su borne es para los cables de Power Grid: une uno al (+) de la subestación.
- **Para seguir** una línea, empieza haciendo clic en su último poste.
- **Para separar secciones**, no las empalmes: deja un hueco y empieza otra al lado.
- **Para quitarlo**, cortacables sobre el raíl o rompe un poste. Recuperas los raíles.

![Cambio de sección](img/tercer_rail_detalle.png)

**El patín del tren**

![El patín](img/patin_nuevo.png)

Entre las ruedas va una viga larga. Delante lleva un bloque con piezas aislantes que entra y sale hacia el raíl, y de él cuelga la zapata con dos bielas y un muelle que la aprieta. Al recogerlo, la zapata se levanta y deja de tocar. La viga ocupa a la vista un bloque más a cada lado: si ahí hay otro bloque, por ese lado se queda corta.

1. Ponlo en el **lateral del tren, a la altura de los bogies**, mirando hacia fuera. Si haces clic en el costado del tren se orienta solo.
2. Une su borne al motor, como harías con el pantógrafo. El contacto de retorno se queda igual.
3. Pon **uno a cada lado**, unidos entre sí: así da igual de qué lado esté el raíl. Para saltar los cortes sin quedarte sin corriente, pon otros lejos, en la otra punta del tren.

El brazo entra y sale solo para ir siempre encima del raíl, también en las curvas. En los cortes cuelga un poco y sube por la rampa siguiente. Alcanza raíles que pasen entre 0,9 bloques hacia dentro y 2,2 hacia fuera del centro de su bloque.

Se maneja como el pantógrafo: clic derecho con la mano vacía lo recoge o lo saca, **mantener** abre el menú de redstone, y acepta el interruptor, la palanca y el botón del panel. También los indicadores de tensión, corriente y potencia.

**Al pasar de una sección a otra** el tren nota lo que haya en cada una. En la prueba, con 150 V en una y 120 V en la siguiente, el motor pasó de 1,38 A a 1,10 A y el tren de 0,46 a 0,30 bloques por tick. En el hueco cae a 0 y, si llevaba más de 1 A, salta un arco.

**Da calambre.** El raíl está a ras de suelo y sin aislar. Si el negativo de tu subestación está unido a una pica de tierra, quien lo pise cierra el circuito con el cuerpo. Con los valores de serie de Power Grid hace daño a partir de unos 375 V. Sin pica de tierra no pasa nada, porque no hay camino de vuelta.

### La subestación

La ménsula es un borne más de Power Grid, así que la subestación se hace con los bloques de Power Grid:

    red de alta ── transformador ─┬─ (+) interruptor o fusible ── ménsula
                                  └─ (−) ── conexión a raíl

- El **transformador** baja la tensión: con 40 vueltas en el primario y 20 en el secundario, 400 V se quedan en 200 V. En Power Grid no hace falta rectificador.
- El **interruptor** o el **fusible** va en serie con el positivo. Al abrirlo, ese tramo se queda sin tensión.
- El cable del interruptor a la ménsula es cable normal de Power Grid.
- **Dos subestaciones en la misma línea** se reparten la corriente, y baja la caída de tensión.
- **Para separar tramos**, no unas dos ménsulas seguidas. El tren pasa el hueco por inercia y los indicadores caen a 0.
- Un final de línea puede ir a un conector pesado en vez de a una ménsula: el sustentador baja hasta los hilos, como en un anclaje.

### Indicadores en el panel de Loconautics

1. Coge el **indicador de locomotora** de Loconautics y haz clic derecho en el **pantógrafo** o en el **patín**. Queda vinculado.
2. Colócalo en una pared del tren o en el **cuadro de mandos** de Loconautics.
3. Con la llave inglesa eliges qué enseña: **tensión** (V), **corriente** (A) o **potencia** (W).

Pon tres indicadores si quieres ver las tres cosas. La aguja marca el nivel, y con las gafas ves el número exacto.

**El máximo de la aguja** se elige en el propio indicador: con la mano vacía, **mantén clic derecho** y suelta en el valor que quieras.

- Tensión: 50, 100, 150, 200, 250, 300, 400, 500, 750, 1000, 1500, 2000, 3000 y 5000 V.
- Corriente: 1, 2, 3, 5, 10, 15, 20, 30, 50, 100, 200 y 500 A.
- Potencia: de 100 W a 200 kW.
- **Auto**, al principio de la barra, se ajusta a lo que mide y solo sube si el valor alto dura alrededor de 1 segundo.

El máximo se guarda en el pantógrafo, así que todos los indicadores que muestran lo mismo de ese pantógrafo lo comparten.

La tensión se mide **entre el hilo y el raíl**, como en un tren de verdad, así que necesita el contacto de retorno. Si la catenaria se queda sin tensión, o el pantógrafo se separa, los indicadores marcan 0.

### El transformador de techo

Sirve para poner la catenaria a más tensión de la que aguanta el motor, como en los trenes reales. Va en el techo, entre el pantógrafo y el motor. Mide **3 bloques de largo, 1 de ancho y 1 de alto**, con tres ventiladores encima, como el de la 470 de Renfe.

![Transformador en el techo](img/transformador_techo.png)

![Transformador de cerca](img/transformador_detalle.png)

**Receta:** 2 conectores pesados con una hélice de Create en medio (arriba), 3 núcleos de transformador (centro) y 3 chapas de hierro (abajo).

**Colocarlo:** queda a lo largo de la dirección en la que miras, con los aisladores altos en la punta más lejana. Si no cabe centrado donde haces clic, se corre un bloque a un lado. Deja un bloque libre entre él y el pantógrafo para que el cable se vea bien.

**Conexión:**

```
 punta delantera        bloque central            punta trasera
 2 aisladores altos     2 conectores debajo       2 aisladores bajos
 ALTA tensión           BAJA tensión, adentro     BAJA tensión, arriba
 (+) pantógrafo         motor, luces...           mangueras, faros...
 (−) toma de raíl
```

Las dos salidas de baja tensión son **la misma**: puedes usar una, la otra o las dos a la vez. Para usar la de abajo, quita el bloque de techo que queda justo bajo el bloque central y conecta los cables desde dentro del tren. Admite todos los cables de Power Grid, también el alambre de hierro.

**Ventiladores:** giran cuando llega tensión por cualquiera de los dos lados, y se paran unos 2 segundos después de que falte. Son solo una textura animada.

**Bobinarlo** se hace igual que en los transformadores de Power Grid, con cable de cobre normal:

1. Clic en un aislador alto, clic en el cuerpo del transformador (vale cualquiera de sus tres bloques) y elige las vueltas.
2. Clic en el otro aislador alto. Ya tienes el primario.
3. Repite con los dos conectores de baja, los de arriba o los de abajo, para el secundario.

Caben 240 vueltas en total y cada vuelta gasta un cable. Con el cortacables quitas las bobinas y recuperas el cable.

| Catenaria | Vueltas primario | Vueltas secundario | Al motor |
|---|---|---|---|
| 500 V | 40 | 20 | 250 V |
| 1000 V | 80 | 20 | 250 V |
| 1500 V | 120 | 20 | 250 V |
| 3000 V | 216 | 18 | 250 V |

Para otra red: **vueltas del primario ÷ vueltas del secundario = tensión de la catenaria ÷ tensión del motor**. Usa unas 18 o 20 vueltas en el secundario: con muy pocas, gasta más en vacío.

**Pérdidas:** en vacío, 0,4 W a 3000 V. Dando 2400 W, entre 6 y 8 W.

**Límite:** en el lado de 250 V aguanta **160 A** seguidos (unos 40 kW). Medido: con 20 vueltas en ese lado se queda en 165 °C a 161 A y se quema a 170 A; con 18 se queda en 169 °C a 181 A y se quema a 190 A. El cable de cobre normal aguanta 80 A, así que para pasar de ahí usa alambre de hierro o de oro (160 A) o reparte la carga entre la salida de arriba y la de abajo. La tensión no tiene un máximo propio.

**Los de un bloque que ya tengas puestos** siguen igual, con su forma, sus vueltas y su límite de 90 A. Si rompes uno, te da el nuevo.

Con las gafas ves las vueltas, la tensión de cada lado, las pérdidas y la temperatura.

**En el panel del tren:** haz clic con el indicador de Loconautics en el transformador, en vez de en el pantógrafo, y colócalo. Puede mostrar:

- **Tensión, corriente y potencia de salida**, medidas en los aisladores bajos. El máximo se elige manteniendo clic derecho, como en los del pantógrafo.
- **Temperatura.** La escala es fija: la aguja al tope son 175 °C, que es cuando se quema. Parado está a la temperatura del ambiente, unos 18 °C.

También vale para la subestación, al revés: 18 vueltas en el lado de 250 V y 216 en el de la catenaria dan 3000 V.

### Luces del tren

| Luz | Para qué | Tensión | Consumo | Receta |
|---|---|---|---|---|
| **Luz de posición** | Brilla y se ve de lejos, pero apenas ilumina | 120 V | 10 W | 2 paneles de cristal encima de 2 chapas de hierro (salen 2) |
| **Faro de tren** | Haz hacia delante, hasta 32 bloques | 240 V | 120 W | Chapa, cristal, chapa / chapa, hueco, chapa / cable de Power Grid abajo en el centro |

**La bombilla.** Las luces salen de la mesa **sin bombilla**: se ve el casquillo vacío detrás del cristal y no encienden. Clic derecho con una **bombilla de Power Grid** para ponerla. Clic derecho con la mano vacía la saca y te la devuelve. Si se funde por sobretensión, el cristal se ve negro por dentro: clic derecho con la mano vacía la tira, o directamente con una bombilla nueva la cambias. Si rompes la luz o la recoges con la llave de Create con una bombilla buena dentro, sale la bombilla también.

![Fundida, con bombilla y sin bombilla](img/bombillas.png)

**Conectarlas.** Dos cables a los bornes + y −, o un solo cable *cord* en cualquier parte de la luz. La polaridad da igual.

- El faro va directo a los 250 V del tren (salida del transformador de techo).
- Las luces de posición van **de dos en dos en serie** a 250 V: cada una se queda con 125 V. Una sola a 250 V se funde.
- Empiezan a brillar al 35 % de su tensión y lucen del todo al 90 %. Por encima de 1,35 veces se funden: clic derecho con una bombilla de Power Grid y como nuevas.

**Color.** Salen blancas. Luz + tinte en la mesa de crafteo, o clic derecho con el tinte sobre la luz ya puesta (no suelta los cables):

| Tinte | blanco | amarillo | naranja | rojo | verde | azul | morado |
|---|---|---|---|---|---|---|---|
| Luz | blanca | cálida | naranja | roja | verde | azul | morada |

**Ángulo del faro.** **Mantén clic derecho** en la mitad derecha del faro y elige en la barra, de 0° a 45°. Solo en faros puestos en una pared. Para saber dónde apunta: *distancia = altura / tangente del ángulo*. A 4 bloques de altura, 12° apuntan a unos 19 bloques y 24° a unos 9.

**Redstone.** **Mantén clic derecho** (en el faro, en la mitad izquierda) y elige lo que hace la señal:

| Modo | Qué hace |
|---|---|
| **La señal da el brillo** (de serie) | 0 apagada, 1 muy tenue, 15 a tope. Mientras no haya recibido ninguna señal, está siempre encendida |
| **La señal la apaga** | Al revés: sin señal luce, con 15 se apaga |
| **Largas; con señal, cortas** (solo faro) | Sin señal apunta recto. Con 15 baja al ángulo que le pusiste, y con valores intermedios se queda a medio camino |
| **Sin efecto** | No hace caso |

Al atenuar baja el consumo de verdad: la luz se comporta como un regulador electrónico, no como una resistencia en serie que tire el resto en calor. A la mitad de tensión efectiva, un cuarto de la potencia (*P = V² / R*).

**Mods de luces.** El haz necesita LambDynamicLights. Sin shader, el color lo pone Contraption Lights. Con shader, Contraption Lights desactiva su color, así que el mod reparte el color por el haz para que lo pinte el propio shader. Está probado con Complementary + Euphoria Patches con la luz de colores activada; con otro shader puede salir con otro tono o sin color.

### Mandos del panel

El **interruptor**, la **palanca** y el **botón** de panel de Loconautics se vinculan directamente a los pantógrafos, a los patines y a las luces. Un patín hace lo mismo que un pantógrafo: sacarlo equivale a subirlo. Haz clic en el bloque con el mando en la mano y luego colócalo en el panel.

| Mando | Pantógrafo | Luz |
|---|---|---|
| **Interruptor** | Encendido lo sube, apagado lo baja | Todo o nada |
| **Palanca** (0 a 15) | Con 1 o más lo sube | Gradual, en 16 pasos |
| **Botón** | Cada pulsación lo sube o lo baja | Mientras dura la pulsación |

**En los faros te pregunta qué quieres controlar: brillo o inclinación.** Haz clic en la opción, o mantén pulsado y suelta encima. Puedes poner dos palancas en el mismo faro, una para cada cosa. La elección se ve en la descripción del mando y se conserva si lo quitas del panel.

- **Inclinación:** la palanca va de 0° al ángulo que tenga puesto el faro. Si lo tiene a 0°, llega hasta 45°.
- **El panel manda sobre la redstone y sobre la mano.** Si quitas el mando, la luz vuelve a su modo y el pantógrafo se queda como estaba.
- **Los mandos que ya tenías puestos en una luz** siguen actuando como redstone, según el modo de la luz. Para elegir, quítalos, desvincúlalos (agachado + clic derecho) y vuelve a vincularlos.

### La manguera entre vagones

![Manguera entre vagones](img/manguera.png)

Lleva la electricidad de un vagón al siguiente. Solo la locomotora necesita pantógrafo, contacto de retorno y transformador.

1. Pon una **manguera** en la pared del extremo de cada vagón, mirando hacia el otro. Lo normal es al lado del knuckle.
2. En la locomotora, une sus bornes a la salida del transformador (o a la tensión que quieras repartir). Rojo es + y azul es −.
3. En el vagón, saca de sus bornes el + y el −, o un solo cable *cord*, hacia las luces o lo que quieras alimentar.
4. Engancha los vagones con el **knuckle** de Loconautics. El cable aparece solo, colgando en forma de U, y la corriente pasa.

- **Distancia:** hasta 3 bloques entre las dos tomas al enchufarse. En las curvas aguanta estirándose hasta 4.
- **Sin enganche no hay cable**, aunque los vagones estén pegados. Al desenganchar se suelta y el vagón se queda sin corriente.
- **Trenes largos:** pon otra manguera en el extremo contrario del vagón y une las dos con cable, + con + y − con −.
- **Varias a la vez:** cada una se une a la más cercana de enfrente. Así puedes llevar, por ejemplo, 250 V por un lado y 120 V por el otro.
- **Con las gafas** ves si está conectada, la tensión y la corriente.

Cada conductor tiene 0,002 Ω, así que en la manguera casi no se pierde: a 100 A caen 0,4 V entre los dos (*V = I · R*) y se pierden 40 W (*P = I² · R*). Eso sí, por la primera manguera pasa **la suma** de lo que gastan todos los vagones de detrás. La manguera no tiene límite de corriente, pero los cables que le conectes sí.

### Steam 'n' Rails

Funciona con sus vías: se reconocen los 51 tipos, incluidas las de vía ancha, estrecha y monorraíl. El recorrido con tren lo he hecho solo sobre la de roble normal: recta, desvío, curva y diagonal.

El tercer raíl se aparta más en vía ancha y menos en vía estrecha. En monorraíl no cabe, y te lo dice.

### Un tren que sé que funciona

Es el que he usado en la prueba. Todo va en fila sobre el eje de la vía:

- **A la altura de los bogies**, seguidos: bogey pequeño, Bearing Axle (mirando al bogey), motor de Power Grid (con el eje hacia el Bearing Axle), un hueco, contacto de retorno, un hueco y otro bogey pequeño.
- **Encima**, un suelo de bloques de hierro de 9 × 3.
- **Sobre el suelo**, el pantógrafo, justo encima del contacto de retorno.
- **Dos cables de cobre**: del pantógrafo al positivo del motor, y del negativo del motor al contacto de retorno.
- **Ménsulas** 6 bloques por encima de la vía, cada 20 bloques, en postes a 3 bloques del eje.

Con 150 V va a 85 rpm y unos 9 bloques por segundo, y consume 1,39 A (208 W). Si sube la tensión, la velocidad sube con el cuadrado. Para ir en sentido contrario, cruza los dos cables del motor.

### Señalización (ETCS, primera fase)

Esta primera fase pone en la vía lo que un tren europeo lee: señales luminosas, balizas y la LEU que las une. Los trenes obedecen a las señales como a las de Create. El equipo del tren y los desvíos están en el apartado siguiente.

| Pieza | Qué hace | Receta |
|---|---|---|
| **Cable de control** | Lleva números de 0 a 15 entre bornes de control. No sirve para corriente | Kelp seco, cable de cobre aislado, kelp seco → 4 |
| **Señal luminosa** | Un panel de 1 × 2 bloques con luces grandes, que se ven de lejos. Corta el cantón y para los trenes, como la señal de Create | Chapas de hierro con cristal rojo, amarillo y lima en la columna central |
| **LEU** | Lee lo que muestra una señal y se lo pasa a una baliza conmutable | Chapas de hierro, 2 tubos de electrones y un comparador |
| **Baliza fija** | Dice siempre lo mismo: un límite de velocidad, inicio o fin de ETCS | Chapa, tinte amarillo, chapa / chapa de cobre debajo → 2 |
| **Baliza conmutable** | Dice lo que le manda la LEU por el cable de control | Baliza fija + tubo de electrones |

**La señal luminosa** se coloca como la de Create: haz clic con ella en la vía y luego en el sitio donde va, mirando en el sentido de la marcha. Funciona sola, no necesita la señal de Create.

- **No trae poste:** ponle detrás una viga (*girder*) de Create, y sus dos soportes se agarran a ella. Así la subes a la altura que quieras.

- **Necesita 120 V** entre sus bornes rojo (+) y azul (−), abajo por detrás. Gasta 20 W.
- **La luz encendida brilla de día y de noche**, ilumina el suelo como una antorcha y tiene un halo de su color. Con *shaders* se ve como una luz más.
- **Sin corriente se apaga, y una señal apagada es una parada:** retiene a los trenes igual que en rojo.
- **Rojo** si el cantón de detrás está ocupado. **Amarillo** si está libre pero la señal siguiente está en rojo o apagada. **Verde** si las dos dejan pasar.
- **Para saber qué muestra la siguiente**, une con cable de control su borne gris (salida, a un lado) con el borne verde (entrada, al otro lado) de esta.

**Las balizas** se colocan como la señal: clic en la vía y luego junto a ella. En la vía aparecen dos cajas amarillas sobre las traviesas; el tren sabrá en qué sentido va por cuál pisa primero. El bloque de al lado es la caja de conexión.

- **La fija** se configura con la llave: el mensaje y, si es un límite, la velocidad, de 10 en 10 km/h.
- **La conmutable** necesita un cable de control desde una LEU. Sin él, o si la LEU se queda sin corriente, da el telegrama por defecto: parada. Es lo que haría una real.

**La LEU** necesita 120 V y gasta 30 W. Tiene un solo borne de control, pero lee de un canal y escribe en otro, que eliges con la llave (de serie, 0 y 1). Así puedes llevar por el mismo cable lo que dice la señal y lo que va a la baliza.

- **Canales:** un cable de control lleva 16 canales a la vez, como un cable de redstone de colores. Si dos bloques escriben en el mismo canal, gana el número más alto.
- **El 0 es siempre lo más restrictivo.** Un cable cortado o sin nadie que escriba se lee como parada.
- **Con las gafas** ves la tensión, el aspecto, el estado del cantón y lo que lee y envía cada bloque.

### Desvíos, velocidad y equipo de a bordo (ETCS, segunda fase)

| Pieza | Qué hace | Receta |
|---|---|---|
| **Vinculador de señalización** | Une dos bloques de señalización: clic en uno y luego en el otro | Tubo de electrones arriba, chapa de hierro abajo en diagonal |
| **Señal de velocidad** | Un cartel blanco con el número, dentro de una caja con visera. No necesita corriente | Tinte rojo, hormigón blanco, chapa de hierro (en columna) → 2 |
| **Señal de velocidad dinámica** | Una pantalla en caja con dos velocidades, normal y reducida | Chapas, cristal negro, tubo de electrones y redstone |
| **Motor de agujas** | Mueve un desvío y cierra el camino que no toca | Chapas, pistón y tubo de electrones |
| **Indicador de dirección** | Pantalla que dibuja con luces hacia dónde va el desvío | Chapas, cristal negro y polvo de piedra luminosa |
| **Antena de balizas** | Va debajo del tren y lee las balizas al pasar | Chapas, tubo de electrones y 3 chapas de cobre |
| **EVC** | El ordenador del tren: guarda lo que dicen las balizas y frena si hace falta | Chapas, 3 tubos de electrones y un mecanismo de precisión |
| **DMI** | La pantalla de cabina: una cuña baja de medio bloque que no tapa la vista | Chapas, panel de cristal y tubo de electrones |

**Unidades de velocidad.** Cada jugador elige si ve km/h, mph o bloques por segundo: en la lista de mods, botón de configuración de este mod, o en `config/powergrid_catenary-client.toml`. Cambia lo que ves en las señales, en la pantalla de cabina y en los menús; a los demás jugadores no les afecta. Por dentro todo va en km/h (1 bloque/s = 3,6 km/h).

**Las señales de velocidad** se cuelgan de una viga de Create, como la señal luminosa: sus soportes se agarran a la viga de detrás. Van dentro de una caja con visera, como las de las vías de verdad: la fija es un cartel blanco con el número en negro; la dinámica, una pantalla negra con el número en blanco, o en amarillo cuando reduce.

- **Solas solo informan:** el maquinista las ve, pero el tren no sabe nada.
- **Para que el tren se entere**, pon una baliza fija en la vía y vincúlala con la señal: clic con el vinculador en la baliza y luego en la señal. La baliza da entonces la velocidad de la señal, y si la cambias, cambia también lo que dice.
- **Informar o actuar:** cada baliza tiene un modo, que se cambia con la llave. *Informar* solo lo muestra en la pantalla de cabina. *Actuar* hace que el EVC lo haga cumplir y frene si el maquinista no lo hace.
- **La fija** se ajusta con la llave, de 5 en 5 km/h (hasta 320).
- **La dinámica** necesita 120 V (bornes abajo por detrás) y tiene dos velocidades. Vincúlala (clic en ella y luego en lo otro, o al revés) con señales luminosas y motores de agujas. Muestra la reducida, en amarillo, si una señal vinculada está en rojo o apagada, o si un desvío vinculado está en posición invertida o moviéndose. Si se queda sin corriente se apaga, y su baliza da la reducida, por seguridad.

**El motor de agujas** se coloca como la señal: clic con él en la vía, antes del desvío (en el tramo común, la *punta*), y luego junto a la vía.

- **Encuentra solo el desvío** más cercano en esa vía, hasta 48 bloques, y sabe qué camino es recto y cuál va a la izquierda o a la derecha, visto desde la punta.
- **Posición normal** es el camino más recto; **invertida**, el otro. Lo cambias con la llave, con una señal de redstone (que lo pone al revés de lo que diga la llave) o por un canal de control (1 = normal, 2 = invertida; elige el canal con la llave).
- **Cierra el camino que no toca para todos los trenes**: los que llevas a mano y los que van por horario. Un tren con horario que necesita el otro camino espera a que lo cambies.
- **Tarda 1,5 s en moverse**, necesita 120 V y gasta 60 W. Mientras se mueve sigue abierto el camino de antes. Sin corriente se queda donde está.
- **Enclavamiento:** no se mueve si hay un tren a menos de 4 bloques del desvío. Ve los trenes de Create y los de Loconautics.
- **No depende de los desvíos de Steam 'n' Rails**: trabaja sobre la vía de Create, así que vale con o sin ese mod.

**El indicador de dirección** es una pantalla negra que se cuelga de una viga y necesita 120 V. Vincúlalo con un motor de agujas. Una línea recta hacia arriba es *recto*; una diagonal a la derecha o a la izquierda, ese camino. Apagado mientras el desvío se mueve, sin corriente o sin vincular.

**El equipo del tren** va en el tren de Loconautics. No lleva cables: se une con el vinculador.

- **La antena** va debajo del suelo, como mucho a 3,5 bloques de los raíles. Vincúlala con el EVC. Lee cada baliza al pasar por encima, solo si va en el sentido que marca la flecha de la baliza en la vía.
- **El EVC** calcula la velocidad del tren y la permitida. Tiene un interruptor de aislamiento (con la llave): aislado no hace nada y el maquinista va por su cuenta.
  - **Límite de velocidad:** a 3 km/h por encima avisa con un pitido; a 8 km/h por encima frena hasta bajar del límite.
  - **Curvas de frenado (como LZB):** cada baliza le cuenta al tren lo que hay por delante, hasta 400 bloques: las balizas siguientes, las señales luminosas y los desvíos con motor, siguiendo la vía por donde están puestas las agujas. Con eso el EVC calcula la velocidad que permite en cada punto para poder frenar a tiempo (a 0,7 bloques/s²) antes de un límite más bajo, o hasta 4 bloques antes de una señal en rojo o apagada. Cerca de la señal deja seguir a 15 km/h para arrimarse. Si la señal se pone en verde mientras te acercas, la curva desaparece. Sólo se hace cumplir si la baliza que lo cuenta está en modo *actuar*; si no, sólo se muestra.
  - **Anuncio de parada** (baliza en amarillo): limita a 30 km/h hasta la siguiente baliza de vía libre.
  - **Parada** (baliza de una señal en rojo, o conmutable sin LEU): frena hasta parar. Tras 3 s parado deja seguir a 30 km/h.
  - **Para frenar da una señal de redstone** por todos sus lados. Ponlo junto al freno de mano de Loconautics, o a lo que quieras que reaccione.
  - Modos: **IS** aislado, **UN** línea sin ETCS, **FS** supervisión total (tras una baliza de inicio de ETCS), **TR** disparo.
- **La DMI** se vincula con el EVC. Es una cuña inclinada que sólo ocupa medio bloque de alto: como un slab, va en la mitad de abajo o en la de arriba según dónde hagas clic al ponerla. Muestra:
  - Arriba, el modo, la siguiente señal (un punto de su color) y el siguiente desvío (una raya recta o inclinada a su lado), cada uno con su distancia en metros (1 bloque = 1 m).
  - En grande, la velocidad del tren; debajo, con ▸, la permitida ahora, curvas incluidas. Se pone naranja al avisar y roja al frenar.
  - A la derecha, el límite de la línea en un cartel blanco, y debajo el siguiente límite con una flecha y su distancia.
  - Abajo, una barra de la velocidad contra la permitida, y la barra de la curva: la distancia al punto donde hay que bajar de velocidad, que se acorta al acercarte, con la velocidad de destino y los metros.

## Qué ley ves en cada sitio

- **Caída de tensión (Ohm, V = I·R).** Cable de catenaria: 0,00015 Ω por bloque. Hilo sencillo: 0,0005 Ω, más del triple, porque lleva un conductor en vez de tres en paralelo. Tercer raíl: 0,00005 Ω por bloque, la tercera parte que la catenaria, porque es una barra de acero y no un cable. Raíl: 0,0002 Ω por bloque. Cada contacto: 0,02 Ω. Un motor a plena carga pide unos 10 A: a 500 bloques pierdes 500 × 0,00035 × 10 = 1,75 V con la catenaria, más 0,4 V en los contactos. Con 20 motores a la vez serían unos 35 V en la línea.
- **Por qué la alta tensión (P = V·I).** A doble tensión, la misma potencia pide la mitad de corriente, así que pierdes la cuarta parte en el cable (I²·R).
- **Por qué el tercer raíl va a 600 o 750 V en la realidad.** Está junto al suelo, así que con más tensión saltaría a tierra. A poca tensión hace falta mucha corriente, y por eso es una barra tan gruesa. El mod no te impide ponerle más.
- **Pérdida por metro (ΔV = I·R).** Cada bloque de tercer raíl son 0,00005 Ω y cada bloque de vía, por donde vuelve la corriente, 0,0002 Ω. A 100 bloques de la subestación caen 0,035 V con un tren de 1,4 A, 2,5 V con 100 A y 12,5 V con 500 A, más lo que pierden los dos contactos (0,02 Ω cada uno).
- **Puentear dos secciones.** Dos patines unidos por cable que tocan a la vez secciones de distinta tensión las conectan a través del tren. En una prueba con 150 V y 120 V pasaron 110 A de una a otra, más de los 80 A que aguanta el cable de cobre. Para evitarlo, usa la misma tensión en las dos, deja un corte más largo que la distancia entre patines, o pon un diodo en serie con cada patín.
- **Resistencias en paralelo.** Alimenta la línea por los dos extremos, o pon otra conexión a raíl al otro lado, y la corriente llega por dos caminos: menos caída. Por eso hay subestaciones cada cierta distancia.
- **Aislamiento.** El secundario de un transformador no está unido a tierra. Por eso la tensión solo tiene sentido entre dos puntos, aquí hilo y raíl.
- **Calor (I²·R).** El tercer raíl aguanta 2000 A, la catenaria 600 A y el hilo sencillo 200 A. Por encima se calienta y se quema, como cualquier cable de Power Grid.
- **Circuito cerrado (Kirchhoff).** Sin retorno por raíl no circula nada, aunque el pantógrafo toque el hilo.
- **Arco.** Si el contacto se pierde con más de 1 A, salta un chispazo. Es solo visual y sonoro.
- **Chispas al rozar.** Mientras el pantógrafo o la zapata llevan corriente, de vez en cuando saltan unas chispas donde tocan: más cuanta más corriente y más rápido va el tren, y más con lluvia, porque el agua empeora el contacto. Nunca son más que unas pocas.

## Lo que todavía simplifica

- El raíl se mide en línea recta hasta cada conexión a raíl (máximo 1024 bloques). No comprueba que la vía llegue de verdad.
- El motor de Power Grid no regenera: al frenar no devuelve energía a la red.
- El tercer raíl queda donde lo pusiste: si cambias la vía, quítalo y vuelve a colocarlo.
- El pantógrafo toca el hilo hasta 1 bloque a cada lado del centro.
- Las curvas de frenado suponen siempre la misma deceleración (0,7 bloques/s²), sin contar el peso ni los frenos del tren.
- Lo que hay por delante se sabe al pasar por una baliza. Si después cambia un desvío, la lista no se recalcula hasta la siguiente baliza (las señales y los límites sí se leen de nuevo). En un desvío sin motor la vista se corta, porque no se sabe por dónde irá el tren.
- La velocidad del tren se mide por lo que se mueve el EVC en el mundo, así que tarda un momento en estabilizarse.
- El enclavamiento mira si hay un tren cerca del desvío, no si la ruta entera está libre.

## Código

Cómo compilarlo está en el [README](../README.md).
