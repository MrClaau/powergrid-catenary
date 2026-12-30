# Catenaria de Power Grid 0.17.0

Minecraft 1.21.1, NeoForge, Power Grid 0.6.2, Create 6.0.x.

## Instalar

Cierra el juego, quita la versión anterior de la carpeta `mods` y copia `powergrid_catenary-0.11.2.jar`. Lo que ya tengas colocado se queda como está. Haz antes una copia de tu mundo. Si juegas en servidor, va en el servidor y en el cliente.

Si usas Loconautics, tiene que ser la **0.1.5 beta o posterior**: en esa versión cambió por dentro el panel de la cabina, y con una anterior el juego te avisa al arrancar en vez de fallar a medias.

## Animaciones dentro del juego

Create explica sus piezas con animaciones (*Ponder*), y este mod trae las suyas. Pon el ratón sobre un objeto, en el inventario o en JEI, y **mantén pulsada la W**: se abre una escena en miniatura que monta la pieza paso a paso y la hace funcionar, con el texto en español o en inglés según tu juego. Si el objeto tiene animación, su descripción lo dice abajo, como en los de Create.

| Animación | Qué enseña | Se abre desde |
|---|---|---|
| Tender Vía ferroviaria | Recta, curva de clic a clic, traviesas vestidas de otro bloque | Vía ferroviaria (que además conserva las tres de la vía de Create) |
| Mover un desvío con el Motor de agujas | Dónde va, las agujas moviéndose, el indicador de dirección y el enclavamiento con un tren encima | Motor de agujas, indicador de dirección |
| Proteger la vía con Señales luminosas | La viga, la corriente, el rojo con el cantón ocupado, la redstone y el amarillo por cable | Señal luminosa |
| Balizas | Baliza fija, baliza conmutable con su LEU, y un tren que frena al leerlas | Las dos balizas, LEU |
| Señales de velocidad | La fija con su baliza vinculada y la dinámica, que reduce con la señal en rojo | Las dos señales de velocidad, vinculador |
| Gestor de señales | El cable amarillo a cada señal, el puesto de mando y un tren cruzando la sección | Gestor, puesto de mando, cable de control |
| Equipar un tren | EVC, antena de balizas, pantalla de cabina y antena de radio, y cómo se vinculan | EVC, DMI, antena de balizas, antena de radio del tren |
| La radio | La antena de vía sobre su poste, su cable al gestor, el alcance y el medidor | Antena de vía, medidor de cobertura, antena de radio del tren |
| Llevar señales lejanas por radio | El concentrador con los cables de dos señales, su único cable a una antena de vía, las dos casillas de la frecuencia y el gestor recibiéndolas desde otra antena | Antena de vía, concentrador de señales |
| Tender la catenaria | Postes, ménsulas, cable, zigzag y alimentación | Las dos ménsulas, los dos cables de catenaria, hilo de contacto, conexión a raíl |
| Catenaria rígida para túneles | El soporte bajo el techo, la barra entre soportes y el pantógrafo rozándola | Soporte de catenaria rígida, catenaria rígida |
| Tomar corriente con el Pantógrafo | Dónde va, cómo sube hasta el hilo y cómo se cablea al motor | Los dos pantógrafos, contacto de retorno |
| Alimentar los trenes con Tercer raíl | Los dos clics, los postes, la alimentación y el patín saliendo hasta el raíl | Tercer raíl, patín de tercer raíl |
| Bajar la tensión con el Transformador de techo | Dónde va, qué aisladores son la alta y la baja, cómo se bobina y la regla de las vueltas | Transformador de techo |
| Corriente y luces a lo largo del tren | La manguera entre dos vagones, la bombilla, las luces de posición en serie y el faro | Manguera entre vagones, luz de posición, faro de tren |

En el índice de Ponder salen todas juntas, en la categoría **Electrificación y señalización ferroviaria**.

![Seis de las animaciones](img/animaciones.png)

Las escenas son una maqueta: enseñan cómo se monta, no ejecutan el mod. Por eso los trenes de las animaciones son un vagón que se desliza, la pantalla del puesto de mando sale sin plano y el transformador sale sin sus bobinas. Lo fino de cada pieza (los cortes del tercer raíl en los desvíos, las tablas de vueltas, el ángulo del faro) sigue estando en esta guía.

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
- **En un desvío se corta** donde pasa la otra vía, y también si hay un bloque en medio. Debajo de ese corte va un cable enterrado, así que la corriente sigue. Las puntas bajan en rampa para que el patín suba sin golpe. El corte mide lo justo para las traviesas de la otra vía: unos 4,75 bloques en el desvío más cerrado que deja hacer Create, y más cuanto más suave sea.
- **Pon los cuatro raíles del desvío**, los dos de cada camino, y pídelos todos desde antes de las agujas: cada uno empieza solo donde cabe (lo ves en verde). Por el lado que la otra vía no cruza no queda ningún corte: yendo recto es el lado contrario al desvío, y yendo desviado el de fuera de la curva, donde su raíl toma el relevo del de la recta.
- **Si en un extremo no cabe el poste**, se pone hasta 3 bloques más adelante y el raíl sigue hasta su punta.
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
3. Pon **uno a cada lado**, unidos entre sí: da igual de qué lado esté el raíl, y en un desvío con raíl a los dos lados el tren no se queda sin corriente, porque el corte solo está en uno. Si solo hay raíl por un lado, pon dos patines de ese lado, uno junto a cada bogie y separados más que el corte.

El brazo entra y sale solo para ir siempre encima del raíl, también en las curvas más cerradas: en cuanto un raíl queda a su alcance, la zapata está encima, vaya el tren a la velocidad que vaya. En los cortes cuelga un poco y sube por la rampa siguiente. En el corte de un desvío aprovecha el raíl del otro camino mientras le llega el brazo, así que va sin raíl unos 3 bloques y no los 4,75 del corte. Alcanza raíles que pasen entre 0,9 bloques hacia dentro y 2,2 hacia fuera del centro de su bloque: junto a los bogies eso llega en cualquier curva, pero un patín en el centro de un vagón muy largo, o muy en la punta, puede quedarse sin alcance en las curvas más cerradas.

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

### Portales del Nether y trenes reencarrilados

Cuando un tren cruza un portal, Loconautics no lo "mueve": guarda cada vagón, lo quita de una dimensión y lo vuelve a crear en la otra. Hace lo mismo dentro de una dimensión cuando reencarrila un tren. Los bloques viajan así sin problema, pero los cables de Power Grid no son bloques, y por eso se perdían:

- El **cable tendido sobre los bloques** se quedaba atrás, suelto en la dimensión de salida.
- El **cable de un vagón a otro** se perdía.
- Si al otro lado el vagón no podía ocupar el mismo hueco interno de Sable porque ya había algo construido allí, **todos** sus cables quedaban apuntando al hueco antiguo y el tren llegaba sin corriente.

Con este mod instalado los cables viajan con su vagón: se guardan al salir y se vuelven a tender al llegar, ya apuntando a donde están ahora sus bloques. Las mangueras se enchufan solas en cuanto los knuckles vuelven a agarrar, y la pantalla de cabina, la antena y la radio siguen vinculadas a su equipo de a bordo.

- **Un cable con un extremo en el suelo** (de una toma de la estación al tren, por ejemplo) no puede seguir al tren. Se queda como hasta ahora: se rompe.
- **Un cable hacia un vagón que no viaja** con el tren se suelta y deja el hilo en el suelo donde estaba.
- No se pierde ni se duplica material: o el cable llega entero o cae como objeto.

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

### Vía ferroviaria

| Pieza | Qué es | Receta |
|---|---|---|
| **Vía ferroviaria** | Una vía de Create con otro aspecto: carril con su forma de verdad y traviesas que puedes vestir de cualquier bloque | 6 chapas de hierro en dos columnas y una losa de piedra lisa en el centro → 8. O una vía de Create por una ferroviaria, y al revés |

Para Create es una vía más de las suyas, igual que las de madera de Steam 'n' Rails: por dentro es el mismo bloque y el mismo grafo de vías. Por eso **todo lo que funciona en la vía de Create funciona en esta**: trenes de Create y de Loconautics, estaciones, señales, vigas, curvas y cuestas, y todo lo de este mod (catenaria, tercer raíl, balizas, motores de agujas). Se coloca igual, con clic y clic para las curvas, y **se une a la vía de Create por los extremos**, así que puedes cambiar solo un tramo.

![La vía ferroviaria en una curva](img/via_ferroviaria.png)

Lo que cambia es el dibujo:

- **El carril** tiene la forma del carril Vignole, el que lleva casi todo el mundo desde el siglo XIX: un **patín** ancho que apoya en la traviesa, un **alma** fina y una **cabeza** por donde rueda la rueda. La cabeza brilla porque las ruedas la pulen; el resto se oxida.
- **Las traviesas** son piezas enteras, con las **sujeciones** a cada lado del carril. Van 2 por bloque, como en Create.

**Traviesas a tu gusto.** Haz **clic derecho en la vía con un bloque entero** en la mano y las traviesas de ese tramo toman su aspecto, como un bloque copycat:

- El primer clic cambia **ese tramo** y las curvas que salen de él.
- Otro clic en un tramo que ya lo tiene lo **extiende por la vía**: 64 tramos en cada sentido, pasando curvas y desvíos.
- Con el botón pulsado vas pintando tramo a tramo según miras.
- Con un **hacha** se hace lo mismo para volver a las de serie.
- El bloque no se gasta: es solo aspecto. Tiene que ir en la mano principal. Para *colocar* el bloque junto a la vía en lugar de vestirla, agáchate, como con cualquier bloque que se puede usar.

![Traviesas de tronco de abeto, pizarra y roble en una recta, y de tablones de abeto en una curva](img/via_traviesas.png)

De serie son de hormigón, como en las líneas modernas. Las de madera aguantan unas décadas y son más ligeras; las de hormigón pesan unos 300 kg cada una, y ese peso es justo lo que se busca: sujeta la vía en su sitio cuando el carril se dilata con el calor o un tren empuja hacia fuera en una curva. Por eso las líneas rápidas las llevan todas de hormigón, y la madera queda para desvíos, puentes y líneas antiguas.

**Curvas amplias y cuestas largas.** Create traza siempre la curva o la cuesta **más corta que cabe** entre los dos clics y rellena con recta lo que sobra; para alargarlas hay que mantener pulsada la tecla de correr. Con la vía ferroviaria es al revés:

- **Usa todo el hueco entre los dos clics.** Si dejas 40 bloques a cada lado de la esquina, la curva sale de 40 bloques de radio; la de Create, de 8. Y una subida se reparte por todo el tramo en vez de concentrarse en unos pocos bloques.
- **Llega más lejos:** hasta **128 bloques** de clic a clic, aunque el servidor tenga más bajo el límite de Create (32 de serie).
- **Con la tecla de correr pulsada** hace lo de Create: la curva cerrada y la cuesta corta, para cuando no hay sitio.
- Las formas son las de Create (giros de 45° o de 90°, curvas en S, cuestas): cambia el tamaño, no lo que se puede trazar. No hay bloque de vía en otro ángulo: Create solo conoce las dos rectas y las dos diagonales, y toda curva empieza y acaba en una de ellas.

![El mismo giro de 90° visto desde arriba: la vía de Create va recta hasta la esquina y gira con 8 bloques de radio; la ferroviaria, con el mismo sitio, traza un arco de 40](img/curvas.png)

![La misma subida de 6 bloques vista de lado: detrás, sobre ladrillo, la vía de Create sube de golpe; delante, sobre piedra, la ferroviaria reparte la subida en 48 bloques](img/cuestas.png)

En el ferrocarril de verdad esto es lo que manda en el trazado. Las rampas se miden en **milésimas** (‰), los metros que sube la vía por cada kilómetro: con rueda de acero sobre carril de acero hay muy poco agarre, así que una línea normal rara vez pasa de 20 o 25 ‰, las de alta velocidad llegan a 35 o 40 ‰ porque a sus trenes les sobra potencia, y mucho más arriba ya hace falta cremallera. Con las curvas pasa igual: la fuerza que empuja al tren hacia fuera crece con el cuadrado de la velocidad y baja con el radio, así que a más radio, más velocidad. En Minecraft todo es mucho más brusco, pero una subida de 1 en 7 se ve mucho mejor que una de 1 en 2, que es lo que da la cuesta corta de Create.

**Curvas en S más redondas.** La curva que une dos vías paralelas es una curva y contracurva; hecha con dos desvíos, en el ferrocarril se llama **escape**. Es donde más se nota la vía de Create:

- **Si la S mide menos de tres veces lo que se desplaza**, Create la cruza siempre a 45°, haya mucho o poco sitio, con un codo cerrado en cada extremo.
- **A partir de tres veces**, deja el centro casi recto y concentra el giro en dos codos cerca de los extremos.

La vía ferroviaria reparte el giro por toda la S. Con los mismos dos extremos traza la forma cuyo punto más cerrado es lo más amplio que cabe:

| Largo de la S, para 5 bloques de desplazamiento | Vía de Create | Vía ferroviaria |
|---|---|---|
| 12 bloques | cruza a 45°, radio 5,8 | cruza a 38°, radio 7,3 |
| 13 bloques | 45°, radio 5,9 | 35°, radio 8,4 |
| 16 bloques | 26°, radio 9,4 | 29°, radio 12,3 |
| 25 bloques | 17°, radio 21,8 | 19°, radio 29,0 |

![La misma curva en S dos veces, vista desde arriba: en la fila de arriba con vía de Create y en la de abajo con vía ferroviaria, que la traza más redonda con los mismos extremos](img/eses.png)

- **El punto más cerrado sale entre un 25 % y un 40 % más amplio.** En las S largas el centro cruza 2 o 3 grados más inclinado: es el precio de repartir el giro.
- **Si quieres una S suave, dale largo:** con cinco veces el desplazamiento cruza a menos de 20°. El mínimo sigue siendo el de Create, el doble de lo que se desplaza.
- **Los extremos no cambian**, ni hacia dónde apuntan: se coloca, se rompe y se circula como siempre.
- **Solo cambia la S a nivel de vía ferroviaria.** Los giros, las cuestas y las curvas de cualquier otra vía quedan como las traza Create.

En una vía de verdad la curva y contracurva es delicada. Al pasar de girar a un lado a girar al otro, los extremos de dos vagones seguidos se desplazan en sentidos contrarios y los topes pueden montarse uno sobre otro. Por eso entre las dos curvas se deja siempre un tramo recto o de transición, y por eso los escapes se montan con desvíos de ángulo pequeño.

**Entrada suave a las rampas de bloques.** Si pones la vía escalón a escalón, Create hace rampas de 45°, un bloque arriba por cada bloque de largo, que se juntan con la vía llana **en esquina**. Una vía de verdad nunca hace esquina: donde cambia la pendiente los carriles se curvan en vertical. Es el **acuerdo vertical**, hueco al pie de la rampa y redondeado en la cima; sin él los vagones se doblarían de golpe unos contra otros por los enganches, y en una cima las ruedas llegarían a perder apoyo.

Con vía ferroviaria esas esquinas se dibujan curvadas, tres cuartos de bloque a cada lado, al pie y en la cima. No hay que hacer nada: sale donde el tramo llano y el de rampa son los dos de vía ferroviaria.

![Una rampa de bloques con vía ferroviaria, delante, y la misma con vía de Create, detrás](img/rampa.png)

- Es **solo dibujo**: el tren sigue girando en la esquina de Create, a 3 píxeles del carril como mucho.
- Una rampa de 45° sigue siendo de 45°. Para una cuesta suave de verdad, traza de clic a clic y deja sitio.

**Cruces a nivel con su hueco de pestaña.** La rueda de un tren lleva por dentro una **pestaña**, un reborde que baja por debajo de la cabeza del carril y es lo que la guía. Para atravesar los carriles de otra vía esa pestaña necesita un paso, así que en un cruce real cada carril lleva una entalla junto a cada carril que cruza, por el lado de dentro. Donde se cruzan dos vías ferroviarias la cabeza de los carriles sale cortada así: ocho huecos por cruce, tanto en ángulo recto como a 45°.

![El cruce de dos vías ferroviarias, con los huecos de pestaña](img/cruce.png)

Lo que no hace:

- **No se cruza a nivel con la vía de Create** (el cruce en X): Create solo cruza una vía consigo misma. Unirlas por los extremos sí se puede.
- Solo vale un bloque **entero**, no losas ni escaleras: la losa sobre la vía ya la usa Steam 'n' Rails para otra cosa.
- Los bloques que el juego colorea según el bioma (hierba, hojas) salen grises, sin ese color.
- El aspecto se guarda con el mundo, tramo a tramo, y se borra al quitar la vía.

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
- **Enclavamiento en confluencias y vía única:** si dos o más señales dan al mismo cantón (dos vías que se juntan, o los dos extremos de una vía única), solo una puede abrir a la vez. Esas señales tienen control de aproximación: están en rojo hasta que llega un tren al cantón de detrás, y entonces abren si el cantón de delante está libre y ninguna otra lo tiene reservado. Lo guardan hasta que el tren ha entrado del todo. Así dos trenes que llegan a la vez no pueden entrar los dos. Con las gafas, la señal dice que espera su turno. Una señal que da sola a su cantón funciona como siempre.
- **Con redstone se queda en rojo**, como la señal de Create: así un puesto de mando puede retener a un tren, por ejemplo en un apartadero mientras otro lo adelanta.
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
| **Antena de radio del tren** | Cuenta al puesto de mando a qué velocidad va el tren. Va vinculada al EVC | Pararrayos encima; chapa, tubo de electrones y chapa debajo |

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
- **No depende de los desvíos de Steam 'n' Rails**: trabaja sobre la vía de Create, así que vale con o sin ese mod. Si usas sus cambios en vez del motor, sobre la vía ferroviaria también se ven las agujas: está más abajo.
- **Las agujas son de verdad, sobre la vía ferroviaria.** En un desvío real hay dos carriles de fuera que no se mueven, las **contraagujas**, y dos de dentro que sí: las **agujas** o espadines. Cada aguja es el arranque de uno de los carriles interiores, afilada en la **punta** y sujeta en el **talón**. La que queda pegada a su contraaguja da continuidad al carril, y por ahí va la rueda; la otra queda separada para dejar pasar la pestaña de la rueda del otro lado. Van unidas por **tirantes**, así que se mueven a la vez, y resbalan sobre unas placas en las traviesas. El motor hace eso mismo: **quita del dibujo de la vía esos dos tramos de carril** y pone en su lugar las dos agujas, que se mueven en el 1,5 s que tarda el motor. Debajo no queda ningún carril fijo. Junto a la vía sale la barra hacia la caja del accionamiento. No hay que colocar nada.
- **Y el corazón también.** Pasadas las agujas, los dos carriles de dentro se cruzan: ese cruce es el **corazón** del desvío. La rueda que va por un carril tiene que atravesar el otro, y su pestaña necesita un hueco. Así que cada carril se corta antes de llegar, en la **garganta**, y se dobla hacia fuera en una **pata de liebre**, que deja un canal para la pestaña; pasado el hueco, los dos carriles vuelven a nacer juntos, afilados en la **punta** del corazón. El tramo entre la garganta y la punta es la **laguna**: ahí nada guía la rueda por ese lado. Para eso están los **contracarriles**, un trozo de carril por dentro de cada carril exterior, enfrente del corazón: sujetan la otra rueda del eje por la cara de dentro y no dejan que la pestaña entre por el lado equivocado de la punta.
- **Traviesas largas.** En un desvío real las dos vías comparten traviesas, cada una más larga que la anterior, hasta que se separan lo bastante para llevar cada una las suyas. Aquí igual: las traviesas de la curva desaparecen y las de la recta se alargan hasta pasar el corazón, con el aspecto que tengan, también si las vestiste de otro bloque.
- **Cuanto más amplia la curva, mejor el corazón.** En un desvío de verdad los carriles se cruzan a muy pocos grados y el corazón es largo y fino. Con la curva amplia que traza la vía ferroviaria queda así; con la más cerrada de Create se cruzan a unos 40° y queda muy corto.
- **En la vía de Create y en las de otros mods no se dibujan agujas ni corazón.** Sus carriles no se pueden quitar del dibujo, y pintar las piezas encima quedaba mal. El motor funciona igual; para ver cómo está puesto tienes el indicador de dirección. Si quieres verlas, pon de vía ferroviaria el desvío: la recta y la curva que salen de él.
- Las traviesas largas salen cuando la vía directa es recta y llana y la desviada sale en curva, que es lo normal. Si no, cada vía conserva las suyas.
- Es solo dibujo: quien cierra el camino sigue siendo el motor.

**Con la palanca de Steam 'n' Rails en lugar del motor.** Si tienes Steam 'n' Rails y un desvío de vía ferroviaria no lleva motor de agujas, el **cambio de vía** de ese mod (el de andesita o el de latón) también lo dibuja entero: agujas, corazón, contracarriles y traviesas largas. Las agujas se mueven cuando accionas la palanca, a mano o con redstone.

- **Colócalo como pide ese mod:** apuntando al **último tramo de vía antes del desvío**, del lado del tronco y mirando hacia donde se separan las dos vías. Puesto más atrás no maneja el desvío, y entonces tampoco se dibuja.
- **Solo desvíos de dos caminos.** El de tres caminos de Steam 'n' Rails funciona igual que siempre, pero se queda con el dibujo de la vía normal.
- **Si en el mismo desvío hay un motor de agujas, manda el motor** y es él quien dibuja las agujas. No pongas los dos: cada uno cerraría el camino por su cuenta.
- **Las agujas tardan medio segundo**, lo que tarda una palanca; el motor tarda 1,5 s.
- **Es un cambio de mano.** El gestor de señales y el puesto de mando no lo conocen: no sale en el plano, no entra en los itinerarios y ningún semáforo se pone en rojo por cómo esté. Para eso está el motor.
- Sin Steam 'n' Rails no cambia nada: este mod no lo necesita.

![El mismo desvío con la palanca de Steam 'n' Rails: arriba la palanca con su tirante y abajo las agujas vistas desde arriba; a la izquierda en vía directa, a la derecha en desviada](img/desvio_palanca.png)

En el ferrocarril de verdad conviven los dos. En las vías de apartado, los talleres y las playas de maniobras, donde se circula despacio y a la vista, los cambios son **de mano**: una palanca con un contrapeso, la **marmita**, que el agente de maniobras vuelca a un lado o al otro. En la vía general los mueve un **motor** y están **enclavados** con las señales: no se puede abrir una señal si las agujas no están en su sitio y comprobadas, ni mover las agujas con la señal abierta o con un tren encima. Es justo la diferencia entre la palanca de Steam 'n' Rails y el motor de este mod.

![Un desvío de vía ferroviaria: las agujas al fondo, el corazón con sus patas de liebre en el centro y un contracarril junto a cada carril exterior](img/desvio_lado.png)

![El mismo desvío desde arriba: de izquierda a derecha, las agujas, los carriles de unión, el corazón y los contracarriles, todo sobre traviesas largas](img/desvio_arriba.png)

![El corazón de cerca y visto desde la cabina: la garganta, las dos patas de liebre, la punta y los contracarriles a los lados](img/corazon.png)

![Las agujas de un desvío: a la izquierda a vía directa, a la derecha a desviada](img/agujas.png)

A la izquierda el desvío está a **vía directa**: la aguja de la izquierda está pegada a su contraaguja y la de la derecha, separada. A la derecha, a **desviada**: al revés. El apartadero lleva traviesas de tablones de abeto.

![Las agujas de lado, a desviada, con los tirantes y la barra del accionamiento](img/agujas_lado.png)

**El indicador de dirección** es una pantalla negra que se cuelga de una viga y necesita 120 V. Vincúlalo con un motor de agujas. Una línea recta hacia arriba es *recto*; una diagonal a la derecha o a la izquierda, ese camino. Apagado mientras el desvío se mueve, sin corriente o sin vincular.

**El equipo del tren** va en el tren de Loconautics. No lleva cables: se une con el vinculador.

- **La antena** va debajo del suelo, como mucho a 3,5 bloques de los raíles. Vincúlala con el EVC. Lee cada baliza al pasar por encima, solo si va en el sentido que marca la flecha de la baliza en la vía.
- **El EVC** calcula la velocidad del tren y la permitida. Son dos sistemas en una caja, cada uno con su interruptor (mantén clic derecho sobre la caja; las gafas dicen cuál está aislado):
  - **Protección de señales (balizas):** el anuncio de parada, la parada y el disparo. Aislada, el tren no frena ante ninguna señal.
  - **Control de velocidad (radio):** el límite de la línea y sus curvas de frenado. Aislado, el tren puede pasarse de velocidad, y además su antena de radio se calla: el puesto de mando deja de ver a qué velocidad va.
  - Con los dos aislados el EVC no hace nada (modo IS) y el maquinista va por su cuenta.
  - **Límite de velocidad:** a 3 km/h por encima avisa con un pitido; a 8 km/h por encima frena con la redstone hasta bajar del límite.
  - **Curvas de frenado (como LZB):** cada baliza le cuenta al tren lo que hay por delante, hasta 400 bloques: las balizas siguientes, las señales luminosas y los desvíos con motor, siguiendo la vía por donde están puestas las agujas. Con eso el EVC calcula la velocidad que permite en cada punto para poder frenar a tiempo (a 0,7 bloques/s²) antes de un límite más bajo, o hasta 4 bloques antes de una señal en rojo o apagada. Cerca de la señal deja seguir a 15 km/h para arrimarse. Si la señal se pone en verde mientras te acercas, la curva desaparece. Sólo se hace cumplir si la baliza que lo cuenta está en modo *actuar*; si no, sólo se muestra.
  - **Anuncio de parada** (baliza en amarillo): limita a 30 km/h hasta la siguiente baliza de vía libre.
  - **Parada** (baliza de una señal en rojo, o conmutable sin LEU): frena hasta parar. Tras 3 s parado deja seguir a 30 km/h.
  - **Regula la velocidad él solo:** en un tren de Loconautics no espera a que te pases. Le quita tracción al tren para que vaya justo por debajo del límite, y si con eso no basta (cuesta abajo, por ejemplo) usa el freno de servicio. En un tren de verdad lo hace el control automático de velocidad (AFB en Alemania). Los límites que solo se muestran no los regula.
  - **El freno de redstone queda para lo demás:** da señal por todos sus lados, de 1 a 15 según lo que haya que frenar. La usa si el tren no obedece, si se salta una señal en rojo, si un rojo aparece demasiado cerca y para retenerlo parado. Ponlo junto al freno de mano de Loconautics, o a lo que quieras que reaccione.
  - Modos: **IS** aislado, **UN** línea sin ETCS, **FS** supervisión total (tras una baliza de inicio de ETCS), **TR** disparo.
- **La antena de radio** va en cualquier sitio del tren, mejor en el techo. Vincúlala con el EVC. Un par de veces por segundo cuenta la velocidad del tren, la permitida y el modo del EVC a las antenas de vía que tenga a 128 bloques o menos. Las gafas dicen si alguna la oye. Sin ella el tren frena igual por las balizas; lo único que cambia es que el puesto de mando no sabe su velocidad.
- **La DMI** se vincula con el EVC. Es una cuña inclinada que sólo ocupa medio bloque de alto: como un slab, va en la mitad de abajo o en la de arriba según dónde hagas clic al ponerla. Muestra:
  - Arriba, el modo, la siguiente señal (un punto de su color) y el siguiente desvío (una raya recta o inclinada a su lado), cada uno con su distancia en metros (1 bloque = 1 m).
  - En grande, la velocidad del tren; debajo, con ▸, la permitida ahora, curvas incluidas. Se pone naranja al avisar y roja al frenar.
  - A la derecha, el límite de la línea en un cartel blanco, y debajo el siguiente límite con una flecha y su distancia.
  - Abajo, una barra de la velocidad contra la permitida, y la barra de la curva: la distancia al punto donde hay que bajar de velocidad, que se acorta al acercarte, con la velocidad de destino y los metros.

### Manejar el tráfico: el gestor de señales y el puesto de mando

En una estación de verdad, el responsable de circulación no mueve agujas y señales una a una: dice "este tren, a la vía 2", y el **enclavamiento** lo hace solo si es seguro. Pone las agujas, las bloquea, comprueba que la vía está libre y que ningún otro tren tiene paso por ella, y solo entonces abre la señal.

| Bloque | Qué hace | Se fabrica con |
|---|---|---|
| **Gestor de señales** | Un armario de 1 × 2 bloques. Maneja las señales que le conectas y las agujas que hay entre ellas | Chapas, tubos de electrones, una LEU y un cofre |
| **Puesto de mando** | Enseña el plano con sus trenes y maneja los gestores que le conectas | Chapas, tubos de electrones, cristal y un bloque de redstone |
| **Antena de vía (radio)** | Un mástil con un panel blanco a cada lado, cada uno mirando a un sentido de la vía; en total 3 bloques de ancho, 2 de alto y 1 de grosor. Oye la radio de los trenes a 128 bloques y se lo cuenta a su gestor | Arriba pararrayos, girder, pararrayos; en medio chapa, girder, chapa; abajo un tubo de electrones en el centro |
| **Concentrador de señales** | Una caja de conexiones con cuatro bornes a cada lado y uno arriba, todos la misma conexión: junta los cables de varias señales en uno solo. No necesita corriente | Chapas de hierro en las esquinas, cable de control en los cuatro lados y un lingote de cobre en el centro |
| **Medidor de cobertura** | Un aparato de mano: dice si la radio llega a donde estás y desde qué antena de vía | Antorcha de redstone arriba a la derecha; debajo, tubo de electrones y chapa de hierro |

**Cómo se monta una sección:**

1. Pon un motor en cada aguja y un semáforo en cada vía **antes** del cruce.
2. Pon otro semáforo en cada vía **después** de la aguja. Sin ellos, las dos vías son un mismo cantón y un tren parado en una cierra también la otra.
3. Pon el gestor de señales donde quieras y dale 120 V por sus bornes rojo y azul.
4. Une con **cable de control** el borne **amarillo** de cada semáforo con el borne amarillo del gestor. El cable puede ir de semáforo en semáforo: vale con que llegue al gestor. Cada tramo de cable alcanza 64 bloques y un gestor lleva hasta 24 señales.

Las agujas no se cablean: el gestor encuentra él solo los motores que hay en los recorridos entre sus señales. Tampoco hay que vincular nada ni elegir canales. Un semáforo que cuelga de un gestor ya no necesita el cable verde hacia la señal siguiente, porque el gestor le dice qué muestra la que tiene delante.

Es lo mismo que en la vía de verdad: junto a cada estación hay una caseta con el enclavamiento, y de ella sale un cable a cada señal. Por eso el plano de un gestor enseña justo su sección, la que forman sus señales.

**El puesto de mando** va a 120 V. Une su borne **gris** con el borne gris de cada gestor que quieras ver, también con cable de control. Enseña la línea entera de esos gestores y los maneja todos. Si pones varios puestos juntos mirando al mismo lado se unen en una mesa larga con una sola pantalla ancha, y basta con dar corriente y cable a uno.

**La radio: saber a qué velocidad va cada tren.** La vía solo sabe si un cantón está ocupado, igual que un circuito de vía de verdad: por eso el plano te dice en qué sección está el tren y nada más. La velocidad solo la conoce el propio tren, y tiene que contarla por radio, como hacen los trenes con ETCS de nivel 2 por GSM-R.

1. En el tren, pon una **antena de radio** y vincúlala con el EVC. El control de velocidad del EVC tiene que estar en servicio.
2. Junto a la vía, pon **antenas de vía** donde quieras tener cobertura. Cada una va a 120 V y oye a los trenes que estén a **128 bloques o menos**, en cualquier dirección: a lo largo de la vía son 128 bloques a cada lado, así que con una cada 250 bloques cubres una línea entera.
3. Une el borne **amarillo** de cada antena de vía con el borne amarillo del gestor, con cable de control, igual que un semáforo. Puede colgar del mismo cable que los semáforos.

**Cómo es la antena de vía.** Ocupa 3 bloques de ancho, 2 de alto y 1 de grosor, y necesita ese hueco libre para ponerse. El bloque del medio es un mástil igual que el girder de Create: ponla encima de un poste de girders y queda como un solo mástil con sus dos paneles arriba, como las antenas de verdad. Cada panel es estrecho, alto y de poco fondo, y mira hacia fuera del mástil: pon la antena con su lado largo a lo largo de la vía y tendrás un panel apuntando a cada sentido, que es como se montan en una línea de tren. Es solo aspecto: la antena oye igual en todas direcciones. Los tres bornes están en la caja que hay al pie del mástil, por delante. Romper cualquiera de sus seis bloques se lleva la antena entera, y no se gira con la llave: si la quieres mirando a otro lado, quítala y vuelve a ponerla.

![La antena de vía sobre un poste de girders; en el suelo, la antena de radio de un tren](img/antenas_de_radio.png)

Mientras una antena del gestor oiga al tren, el plano sabe su velocidad, su límite y qué hace su EVC. Fuera de cobertura, con el control de velocidad aislado o sin antena en el tren, el plano sigue enseñando el tren en su cantón, pero sin esos datos. Las gafas sobre una antena de vía dicen a cuántos trenes oye.

**El medidor de cobertura.** Sirve para saber dónde llega la radio sin tener que pasar un tren. Llévalo en cualquiera de las dos manos: lo que mide sale escrito encima de la barra de objetos y se renueva dos veces por segundo.

- **Sin mirar a ninguna antena** mide **donde estás tú**: si hay cobertura, de qué antena de vía (te da sus coordenadas) y a cuántos bloques la tienes; si te oyen varias, cuántas más. Recorre la línea con él en la mano y verás dónde se acaba.
- **Mirando a una antena de vía**, hasta a 24 bloques, dice cómo está **esa antena**: en servicio, sin gestor o sin corriente, a cuántos trenes oye y cuánto alcanza.
- **Mirando a la antena de radio de un tren** mide en el sitio de esa antena, también con el tren en marcha.
- **Sin cobertura** te dice por qué: no hay ninguna antena cerca, la más cercana queda demasiado lejos (y a cuántos bloques), o la que debería oírte no tiene corriente.
- **En naranja:** te oye una antena que no está unida a ningún gestor, así que ningún plano verá ese tren.
- **Clic derecho** deja la lectura escrita en el chat, para apuntarla o compararla con otra.

**Menos cables: el concentrador de señales.** En una estación con muchas señales acaban llegando al gestor tantos cables como señales. El concentrador es una caja de conexiones que se pone junto a la vía: tiene **cuatro bornes amarillos a cada lado y uno arriba**, y los nueve son por dentro el mismo punto. Lleva a sus lados el borne amarillo de las señales que tengas cerca y saca de arriba **un solo cable** hacia el gestor, hacia otro concentrador o hacia una antena de vía.

- No necesita corriente ni se configura. Solo admite cable de control.
- Da igual qué borne uses para qué: el de arriba está ahí para que el cable que sigue salga limpio.
- Se pueden encadenar: un concentrador en cada cabecera de la estación y un cable entre los dos.
- No aumenta lo que lleva un gestor: siguen siendo 24 señales.
- Con las gafas dice cuántas señales y cuántas antenas cuelgan de su cable, y si ese cable llega a algún gestor.

**Secciones lejanas: el enlace por radio entre antenas.** Un tramo de cable de control alcanza 64 bloques. Para mandar desde un gestor las señales de una zona que queda más lejos, las antenas de vía pueden **hablarse entre ellas**:

1. En la zona lejana, cablea las señales a una antena de vía (borne amarillo con borne amarillo, directamente o a través de un concentrador). Esa antena necesita sus 120 V.
2. El gestor ya tiene su antena, cableada a su borne amarillo.
3. Dales a las dos la **misma frecuencia**. En el mástil, encima de la caja de los bornes, cada antena tiene una placa con **dos casillas**: haz clic derecho en cada una con un objeto en la mano, como en un enlace de redstone de Create. Las dos antenas tienen que llevar los mismos dos objetos y en el mismo orden. Con la mano vacía, el clic vacía la casilla.

Desde ese momento los bornes amarillos de las dos antenas se comportan como si hubiera un cable entre ellos. El gestor toma las señales lejanas, encuentra las agujas que haya entre ellas y las dibuja en su plano, y las antenas lejanas le cuentan también la velocidad de los trenes que oyen.

![Una antena de vía con los dos objetos de su frecuencia; a la derecha, una señal lejana, su concentrador y la antena que la lleva por radio](img/enlace_por_radio.png)

- **128 bloques como mucho** entre una antena y la siguiente, medidos de pie a pie y contando la altura.
- **Hacen de repetidor.** Con varias antenas en la misma frecuencia, cada una a 128 bloques o menos de otra, el enlace va saltando de una a la siguiente: basta con que una de ellas esté cableada al gestor.
- **Las dos casillas vacías significan "no hablo con nadie".** Así las antenas que ya tenías siguen como estaban, y dos estaciones vecinas no se mezclan por descuido.
- **Una frecuencia por gestor.** Si las antenas de dos gestores comparten frecuencia y se alcanzan, sus cables pasan a ser uno solo. Ninguna señal obedece a dos gestores (se la queda el que la tenía), pero el reparto deja de ser el que pensabas.
- **Sin corriente no hay enlace.** Si una antena se queda sin 120 V, las señales del otro lado dejan de pertenecer al gestor a los cinco segundos y vuelven a funcionar solas, como señales automáticas. Al volver la corriente, el gestor las recupera.
- Los dos objetos son solo una etiqueta. La antena no enciende ni apaga los enlaces de redstone de Create que lleven los mismos, ni ellos la afectan a ella.
- Las gafas y el medidor de cobertura, mirando a una antena, dicen cómo está su enlace: sin frecuencia, sola en su frecuencia, o enlazada con cuántas antenas.

Con el enlace por radio es fácil mandar señales que quedan lejos del gestor, donde no hay nadie. No hace falta dejar nada cargado: el gestor sigue trabajando aunque su trozo de mundo no lo esté, y sus señales y sus agujas también (lo cuenta más abajo *Donde no hay nadie*). Si lo que no está cargado es una antena intermedia, el gestor conserva las señales que tenía al otro lado hasta que pueda volver a preguntarle.

También esto sale de la vía de verdad. Las señales, los motores de agujas y los circuitos de vía de una zona no llevan cada uno su cable hasta el enclavamiento: van a un **armario de vía** cercano, y de armario en armario corre un cable troncal de muchos hilos. Y cuando el enclavamiento queda lejos, lo que viaja ya no es un hilo por aparato sino datos: las estaciones base de GSM-R se unen a su central por fibra o, donde no la hay, por **radioenlace** de microondas de torre a torre, que necesita que cada torre "vea" a la siguiente. De ahí lo del alcance y lo de poner repetidores.

En una línea de verdad la cobertura se comprueba igual, a lo grande: antes de abrirla, un tren laboratorio la recorre registrando el nivel de señal de GSM-R metro a metro. Donde circula ETCS de nivel 2 las estaciones base van cada pocos kilómetros y con las zonas de cobertura solapadas, para que si cae una la siguiente tape el hueco: un tren que pierde la radio más de unos segundos frena solo.

**Con Power Grid Utilities o con CC:Tweaked.** Si tienes CC:Tweaked, los semáforos, las antenas de vía, los gestores y los puestos de mando son también nodos de su red de cable. Entonces el cable de control de Power Grid Utilities, que lleva esa red, sirve igual que el de este mod: un semáforo pertenece al gestor que está en su misma red. El cable de red de CC:Tweaked pegado al bloque también vale.

**El plano** es el de un puesto de mando de verdad (un CTC), no un mapa:

![El plano de un óvalo con apartadero](img/plano_ctc.png)

- **Todas las secciones miden lo mismo.** De una señal a la siguiente hay siempre el mismo trozo de línea, tenga la vía 20 bloques o 500. Lo que cuenta es el orden, no la distancia.
- **Las vías de una estación salen una encima de otra**, y la aguja se dibuja abierta hacia la vía a la que manda.
- **Una vía que da la vuelta se corta y se estira.** Un óvalo sale como una línea recta con la misma letra (A, B...) en los dos extremos: el tren que sale por una A entra por la otra. Se corta por su tramo más largo.
- **Cada tren se queda quieto en el centro de la sección que ocupa** y salta a la siguiente cuando entra en ella, como en un panel de verdad: el plano dice en qué sección está el tren, no en qué punto de ella. En su etiqueta solo va el nombre. Si dos trenes comparten sección, se reparten a lo largo de ella en el orden en que van por la vía.
- **Colores:** gris es vía libre, rojo es un cantón con tren y verde un paso dado.

Haz clic en el gestor para ver su sección, o en el puesto de mando para ver la línea entera. La pantalla del puesto de mando enseña el plano en directo sin abrirlo.

![El puesto de mando con el plano en su pantalla](img/puesto_de_mando.png)

- **Dar paso a un tren:** clic en su señal (S1, S2...) y clic en el número del sitio al que va.
- **Ver los datos de un tren:** cada tren es un bloque de color con su nombre. Haz clic en él y abajo salen tres líneas:
  - cuántos vehículos lleva y qué señal tiene delante, con su color;
  - su **horario**, si tiene uno de Create o de Loconautics: por qué parada va, a qué estación y si está en marcha, esperando en la estación o detenido ante una señal;
  - lo que cuenta por **radio**: velocidad, velocidad permitida, modo del EVC, distancia a su señal y si está frenando. Sin radio lo dice, y esos datos no salen.

  En el plano se dibuja además el camino que tiene por delante hasta la próxima señal en rojo.

  ![Los datos de un tren, con su radio](img/plano_tren.png)
- **Automática o a mano:** cada señal tiene su botón de modo. En azul va sola; en amarillo está en rojo hasta que tú das paso. Arriba puedes cambiarlas todas a la vez.
- **Cómo decide el automático:** da paso por orden de llegada, por la vía libre más recta, y evita mandar un tren a esperar detrás de otro si hay otra vía. No mira a dónde quiere ir cada tren: si un tren tiene que ir a una vía concreta, dale paso tú.
- **Si la vía está ocupada:** el paso que pides queda en espera y se da solo cuando se libera.
- **Anular:** puedes quitar el paso mientras el tren no haya entrado. Si la señal era automática, pasa a mano. Hazlo con el tren lejos: si está encima, se encontrará la señal en rojo de golpe.

Mientras un tren tiene paso, sus agujas están **enclavadas**: ni la llave, ni la redstone, ni un canal las mueven. Las señales que no maneja ningún gestor siguen abriendo solas, como en plena vía.

**Donde no hay nadie.** Los trenes de Create y de Loconautics siguen circulando por la vía aunque no haya ningún jugador cerca, y el gestor sigue con ellos: se guarda con el mundo, no con su bloque. Da igual que lo que no esté cargado sea la estación, el gestor o las dos cosas.

- Los itinerarios dados siguen dados, y las señales en automático siguen pidiendo paso para el tren que llega.
- Las agujas se mueven igual: tardan lo mismo, no se mueven con un tren encima y quedan enclavadas mientras el itinerario las tiene.
- Las señales retienen a los trenes o los dejan pasar igual, y solo se abren cuando la aguja ya está en su sitio.
- El puesto de mando enseña esa zona como cualquier otra: vías, agujas, señales y en qué cantón está cada tren. Desde él puedes dar y anular itinerarios.
- Lo que no llega es la radio. La velocidad y el modo los cuenta la antena del tren, que es un bloque que ahí no existe mientras el tren no está cargado: el tren sale en su cantón, sin esos datos.
- A una señal o a un motor de aguja sin cargar se le supone la corriente que tenía la última vez que se le vio. Una señal que se quedó apagada sigue siendo una parada.
- Si quitas el gestor, sus señales vuelven a trabajar solas, también las que están lejos y sin cargar: ningún tren se queda esperando un paso que ya nadie puede dar.

Así funciona la vía de verdad. El enclavamiento es una máquina en una caseta, y trabaja haya alguien en la estación o no. El **telemando** (CTC) lo maneja desde un puesto central que puede estar a cientos de kilómetros, y el regulador nunca ve la vía: solo ve lo que el enclavamiento le cuenta en el panel, que es qué cantones están ocupados, cómo están las agujas y qué muestran las señales.

**En monitores de CC:Tweaked.** Si tienes ese mod, el plano también sale en sus monitores y se maneja tocándolos. No hay que copiar ningún programa, viene con este mod:

1. Pon un ordenador avanzado pegado al puesto de mando (o al gestor), o únelos con módems de cable.
2. Pon monitores **avanzados** pegados al ordenador, o en la misma red de cable. Con 3 × 2 ya se lee; con 5 × 3 va cómodo.
3. Escribe `mando` en el ordenador. En inglés es `railplan`. Con `mando instalar` arranca solo cada vez que se encienda el ordenador, y `help mando` lo explica en el juego.

![El plano en monitores de CC:Tweaked](img/mando_monitor.png)

Toca una señal y luego el número al que va el tren, igual que en la mesa. Toca un tren y abajo salen sus datos: señal siguiente, horario y, si hay radio, velocidad. Con − y + amplías el plano, y ampliado, tocar un sitio vacío lo centra ahí.

Para tus propios programas, el puesto de mando es el periférico `railway_control`, el gestor `railway_manager`, cada semáforo `railway_signal` y cada antena de vía `railway_antenna`:

| Función | Qué hace |
|---|---|
| `setRoute("S1", 2)` | Da paso desde S1 al destino 2 |
| `cancelRoute("S1")` | Lo quita, si el tren aún no ha entrado |
| `setAutomatic("S1", true)`, `setAllAutomatic(false)` | Pone una señal, o todas, en automático o a mano |
| `getSignals()`, `getRoutes()`, `getTrains()` | Listas con lo que hay ahora: nombre, color, estado... |
| En cada tren: `radio`, `service` | `radio` solo está mientras una antena lo oye: `speed`, `permitted` y `enforced` en km/h, `mode`, `braking`, `warning`. `service` solo si tiene horario: `stop`, `stops`, `bound`, `doing` |
| `getState()`, `getPlan()` | Todo junto; `getPlan()` añade el dibujo de las vías |
| En un semáforo: `getAspect()`, `isPowered()`, `isManaged()` | Qué muestra, si tiene corriente y si cuelga de un gestor |
| En una antena de vía: `getTrains()`, `getRange()`, `isPowered()` | Lo que le cuenta cada tren que oye, su alcance en bloques y si tiene corriente |
| En una antena de vía: `getLinked()`, `getLinkRange()`, `getFrequency()` | Con cuántas antenas está enlazada por radio, a cuántos bloques pueden hablarse y los dos objetos de su frecuencia |

Los sitios del plano van en casillas del dibujo, no en bloques del mundo. Un `path` es `x, z, x, z...`, con `false` dos veces donde la vía está cortada, y `portals` son las letras de los cortes.

**Los canales** son otra cosa, y casi nunca hacen falta. Un cable de control lleva 16 números a la vez, como si fueran 16 hilos, y dos bloques se entienden si usan el mismo. Todos los semáforos vienen en el canal 1, así que funciona sin tocar nada. Cámbialo solo si quieres llevar dos cosas distintas por el mismo cable.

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
- Un desvío que no maneja ningún gestor de señales solo mira si hay un tren cerca antes de moverse, no si la ruta entera está libre. Con gestor sí se comprueba entera.
- El plano dibuja como mucho 6000 tramos de vía, y un gestor lleva 24 señales.
- Las agujas, el corazón, los contracarriles y las traviesas largas de un desvío solo se dibujan donde lo maneja un motor de agujas (o el cambio de vía de Steam 'n' Rails) y el desvío es de vía ferroviaria. Sin ninguno de los dos, los carriles se cruzan sin más, como en Create.
- La entrada curva de las rampas de bloques es solo dibujo: el tren sigue el camino de Create. Lo mismo los huecos de pestaña de los cruces.

## Código

Cómo compilarlo está en el [README](../README.md). Los escenarios de las animaciones salen de `tools/ponder/sets.py` y sus textos de `tools/ponder/lang.py`.
