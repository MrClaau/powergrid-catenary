"""The words of the scenes, in the four languages of the mod.

English lives in the storyboards (Ponder numbers each text of a scene as it is asked for); this reads it from
there, pairs it with the Spanish below and writes both into the language files. Run from the repository:

    python tools/ponder/lang.py            writes the four files
    python tools/ponder/lang.py check X    compares with the words the game itself gave (ponder_lang.json)
"""
import json
import os
import re
import sys

SCENES = 'src/main/java/com/clau/catenary/client/ponder/'
LANG = 'src/main/resources/assets/powergrid_catenary/lang/'
KEY = 'powergrid_catenary.ponder.'
STRING = r'"((?:[^"\\]|\\.)*)"'

# Spanish of Spain; the other two differ in a few words, further down.
SPANISH = {
    'tag.railway': ['Electrificación y señalización ferroviaria',
                    'Catenaria, vía, señales y el equipo que llevan los trenes para obedecerlas'],
    'railway_track': [
        'Tender Vía ferroviaria',
        'La Vía ferroviaria es la vía de Create con otro aspecto: carriles con perfil de verdad y traviesas que puedes vestir',
        'Para Create es una vía más de las suyas: todo funciona sobre ella, y se une a la vía de Create por los extremos',
        'Las curvas y las cuestas van de clic a clic y aprovechan todo el hueco entre los dos: hasta 128 bloques',
        'Con la tecla de correr pulsada al colocarla salen las curvas cerradas de Create',
        'Haz clic derecho en la vía ya puesta con cualquier bloque entero y sus traviesas toman ese aspecto',
        'Otro clic lleva ese aspecto a lo largo de la línea. Un hacha les devuelve el suyo',
        'Donde se bifurca, un Motor de agujas convierte las dos vías en un desvío de verdad',
    ],
    'point_machine': [
        'Mover un desvío con el Motor de agujas',
        'Donde una vía se bifurca, algo tiene que decidir por dónde van los trenes. Sin nada, los dos caminos están abiertos',
        'Haz clic con el Motor de agujas en la vía, antes de la bifurcación, y luego colócalo al lado',
        'Encuentra la bifurcación él solo, hasta 48 bloques más allá',
        'Sobre Vía ferroviaria dibuja un desvío de verdad: dos agujas unidas por tirantes, que se mueven con él',
        'Y el corazón donde se cruzan los carriles de dentro, los contracarriles y las traviesas largas',
        'Funciona a 120 V. Lo mueven la redstone, la llave, el Cable de control o un Gestor de señales',
        'Tarda un segundo y medio, y cierra el otro camino a todos los trenes, los que llevas a mano y los de horario',
        'Vincúlale un Indicador de dirección con el Vinculador de señalización, y enseña a los maquinistas cómo están las agujas',
        'Está enclavado: no se mueve con un tren a menos de 4 bloques de las agujas, ni con un itinerario dado por ellas',
    ],
    'line_signal': [
        'Proteger la vía con Señales luminosas',
        'Las Señales luminosas se colocan como las señales de tren de Create: haz clic en la vía con una y luego en el sitio de al lado',
        'No trae poste. Ponle detrás una viga metálica y sus dos soportes se agarran a ella, a la altura que quieras',
        'Funciona a 120 V entre sus bornes rojo y azul. Sin corriente se apaga, y una señal apagada es una parada',
        'Se pone en rojo mientras haya un tren en el cantón que tiene detrás, y retiene ahí al siguiente',
        'Una señal de redstone la deja en rojo, para tener un tren esperando',
        'Une su borne verde con el gris de la señal siguiente con Cable de control: se pone en amarillo mientras aquella esté en rojo',
    ],
    'balises': [
        'Balizas: lo que las señales les dicen a los trenes',
        'Las balizas se colocan como las señales: clic en la vía y luego al lado. Aparecen dos cajas amarillas en las traviesas',
        'El tren sabe en qué sentido va por la caja que pisa primero',
        'Una Baliza fija dice siempre lo mismo: un límite de velocidad, o dónde empieza o acaba el ETCS. Se ajusta con la llave',
        'Una Baliza conmutable dice lo que le manda una LEU, y la LEU lee una Señal luminosa',
        'El Cable de control va del borne gris de la señal a la LEU, y de la LEU a la baliza',
        'Sin cable, o con la LEU sin corriente, dice parada: el lado seguro, como haría una de verdad',
        'Un tren con Antena de balizas y EVC lee cada baliza al pasar por encima, y frena él solo ante la señal en rojo',
    ],
    'speed_signs': [
        'Señales de velocidad que los trenes saben leer',
        'Las Señales de velocidad se cuelgan de una viga, como las luminosas. Solas solo informan al maquinista, no al tren',
        'Pon una Baliza fija en la vía y vincula las dos con el Vinculador de señalización: clic en la baliza y luego en la señal',
        'Ahora la baliza da a cada tren la velocidad de la señal',
        'La llave ajusta el número de la señal, y si su baliza solo informa o actúa',
        'Informar lo muestra en la pantalla de cabina. Actuar hace que el EVC obligue al tren a cumplirlo',
        'La Señal de velocidad dinámica es una pantalla que funciona a 120 V y guarda dos velocidades: la normal y una reducida',
        'Vinculada a señales y Motores de agujas, muestra la reducida mientras una señal esté en rojo o un desvío esté invertido',
    ],
    'signal_manager': [
        'Llevar una sección desde el Gestor de señales',
        'El Gestor de señales es el enclavamiento de una sección de línea: un armario de dos bloques de alto que funciona a 120 V',
        'Une el borne amarillo de cada señal de la sección con su borne amarillo, con Cable de control',
        'El cable puede seguir de señal en señal, 64 bloques por tramo. Un gestor lleva 24 señales',
        'Los Motores de agujas no se cablean: encuentra él solo los que hay entre sus señales. Ni vínculos ni canales',
        'Haz clic derecho en él para ver el plano de su sección. Clic en una señal y luego en el sitio al que va el tren',
        'Pone las agujas, las bloquea y abre la señal solo si el camino está libre',
        'El Puesto de mando enseña ese plano en directo en su pantalla',
        'Une su borne gris con el borne gris de cada gestor: enseña y maneja la línea entera',
        'En el plano cada tren está en el cantón que ocupa. Una señal se abre sola, o espera a que tú des paso',
    ],
    'onboard': [
        'Equipar un tren para que obedezca a las señales',
        'El EVC es el ordenador del tren. Guarda lo que dicen las balizas y frena si el maquinista no lo hace',
        'La Antena de balizas va bajo el suelo, como mucho a 3,5 bloques de los raíles',
        'Aquí nada lleva cables: une cada pieza al EVC con el Vinculador de señalización',
        'La DMI es la pantalla de cabina: velocidad y velocidad permitida, la próxima señal y desvío, y la curva de frenado',
        'La Antena de radio del tren cuenta a las Antenas de vía a 128 bloques o menos a qué velocidad va el tren',
        'Para frenar, el EVC da señal de redstone por todos sus lados: ponlo junto al freno de mano',
        'Mantén pulsado el clic derecho sobre él para aislar la protección de señales o el control de velocidad',
    ],
    'radio': [
        'Ver a qué velocidad van los trenes, por radio',
        'La Antena de vía es un mástil con un panel a cada lado: tres bloques de ancho y dos de alto',
        'Ponla sobre un poste de vigas, con su lado largo a lo largo de la vía',
        'Funciona a 120 V, y un Cable de control une su borne amarillo con el del Gestor de señales, como una señal',
        'Oye la Antena de radio de todos los trenes a 128 bloques o menos, en cualquier dirección',
        'Mientras la oye, el plano enseña la velocidad de ese tren, su límite y lo que hace su EVC',
        'Con una cada 250 bloques cubres una línea; a 128 además se hablan entre ellas. Fuera de alcance el plano sigue enseñando el cantón',
        'Lleva en la mano un Medidor de cobertura para saber si la radio llega a donde estás, y desde qué antena',
        'Mira con él a una antena para ver cómo está esa',
    ],
    'radio_link': [
        'Llevar señales lejanas por radio',
        'El Concentrador de señales: cuatro bornes a cada lado y uno arriba, todos unidos',
        'Cablea a sus lados el borne amarillo de las señales cercanas. No necesita corriente',
        'De arriba sale un solo cable: a un gestor, a otro concentrador o a una Antena de vía',
        'El Gestor de señales está lejos, cableado a su propia antena',
        'Pon los mismos dos objetos en las dos casillas de las dos antenas: es su frecuencia, como en un Enlace de redstone',
        'Las antenas de una misma frecuencia se hablan hasta a 128 bloques, y cada una se lo pasa a la siguiente',
        'El gestor tiene ahora esas señales como si estuvieran cableadas a él, y su plano dibuja toda la zona',
        'Las dos antenas necesitan corriente. Con las dos casillas vacías, una antena no habla con ninguna otra',
    ],
    'catenary': [
        'Tender la catenaria',
        'Levanta postes junto a la vía, como mucho a 3,5 bloques: uno cada 20 bloques más o menos, y nunca a más de 48',
        'Haz clic con la Ménsula de catenaria en el lado del poste que mira a la vía',
        'Busca la vía y ajusta sola su alcance y su giro. Mantén pulsado el clic derecho sobre ella para corregirlos',
        'Con el Cable de catenaria, clic en una ménsula y clic en la siguiente',
        'Tiende el sustentador, las péndolas y los dos hilos de contacto que roza el pantógrafo',
        'Las ménsulas llevan el hilo a un lado y luego al otro: el zigzag que reparte el desgaste del pantógrafo',
        'Aliméntala desde una subestación: el positivo a cualquier ménsula y el negativo a una Conexión a raíl junto a la vía',
        'Los carriles son el camino de vuelta de la corriente',
    ],
    'third_rail': [
        'Alimentar los trenes con Tercer raíl',
        'Con el Tercer raíl en la mano, haz clic en el suelo junto a la vía donde empieza, y otra vez donde acaba',
        'Sigue la vía él solo por curvas, cuestas y desvíos, hasta 128 bloques de una vez',
        'Sale un poste cada 20 bloques. Para seguir una línea, empieza en su último poste',
        'Lleva el positivo de la subestación a cualquier poste. Los carriles son el camino de vuelta, como con la catenaria',
        'El Patín de tercer raíl va abajo en el lateral del tren, junto a los bogies, mirando hacia fuera',
        'Su brazo sale hasta el raíl y un muelle aprieta la zapata contra él',
        'Cabléalo como un pantógrafo: al motor, y el motor a un Contacto de retorno por raíl',
        'Pon uno a cada lado: donde un desvío corta el raíl por un lado, el otro patín lo sigue teniendo',
        'Cuidado con los pies: el raíl va desnudo. Si la subestación tiene toma de tierra, pisarlo da calambre',
    ],
    'rigid_catenary': [
        'Catenaria rígida para túneles',
        'En un túnel no cabe un hilo colgante. Ahí el hilo de contacto es una barra rígida bajo el techo',
        'Cuelga un Soporte de catenaria rígida del techo, sobre la vía y mirando a lo largo de ella. Uno cada 12 bloques como mucho',
        'Con la Catenaria rígida, clic en un soporte y clic en el siguiente. No cuelga: va recta',
        'El pantógrafo roza su cara de abajo. Deja el pie del soporte entre 0,75 y 3,75 bloques por encima del pantógrafo',
        'Alimenta cualquier soporte con un cable, como una ménsula. La barra aguanta 1500 A',
        'En la boca del túnel, un cable de la última ménsula al primer soporte une las dos líneas',
    ],
    'roof_transformer': [
        'Bajar la tensión de la línea con el Transformador de techo',
        'Una catenaria de verdad lleva mucha más tensión de la que aguanta un motor. El tren la baja él mismo',
        'El Transformador de techo mide tres bloques. Queda a lo largo de donde miras, con los aisladores altos en la punta lejana',
        'Los aisladores altos son el lado de alta: uno al pantógrafo y el otro al Contacto de retorno por raíl',
        'La baja sale dos veces, arriba en la punta trasera y debajo del centro: para el motor, las luces y las mangueras',
        'Se bobina como un transformador de Power Grid: con cable, clic en un aislador, clic en el cuerpo y eliges las vueltas',
        'Vueltas de alta ÷ vueltas de baja = tensión de la línea ÷ tensión del motor. 120 y 20 sacan 250 V de 1500 V',
        'Sus ventiladores giran mientras tenga tensión. El lado de baja aguanta 160 A, unos 40 kW',
    ],
    'carriages': [
        'Corriente y luces a lo largo del tren',
        'La Manguera entre vagones lleva la corriente al vagón siguiente. Pon una en la pared del extremo de cada uno, mirando al otro',
        'En la locomotora, cabléala a la alimentación del tren: el rojo es + y el azul es −',
        'Engancha los dos vagones y el cable se enchufa solo. Al desengancharlos se suelta',
        'Así solo la locomotora necesita pantógrafo, transformador y Contacto de retorno por raíl',
        'Las luces del tren vienen sin bombilla. Haz clic derecho en ellas con una bombilla de Power Grid',
        'La Luz de posición funciona a 120 V: pon dos en serie entre los 250 V del tren',
        'El Faro de tren funciona a 240 V y lanza un haz hasta 32 bloques por delante',
        'Tiñe una luz para cambiarle el color. Mantén pulsado el clic derecho para inclinar un faro o elegir qué hace la redstone',
    ],
    'pantograph': [
        'Tomar corriente con el Pantógrafo',
        'El Pantógrafo va en el techo, mirando hacia donde avanza el tren',
        'Su codo se pliega hacia delante: deja libres los dos bloques de delante',
        'En un tren ensamblado sube solo hasta tocar el hilo de contacto, entre 0,75 y 3,75 bloques por encima de su base',
        'Cabléalo al motor, y el motor a un Contacto de retorno por raíl bajo el tren',
        'La corriente baja del hilo y vuelve por los carriles',
        'Un clic derecho con la mano vacía lo baja o lo sube, y una señal de redstone lo mantiene bajado',
        'Mantén pulsado el clic derecho para elegir qué hace la señal',
    ],
}
# Sleepers are masculine there: what agrees with them goes first.
AMERICAN = [('las traviesas largas', 'los durmientes largos'), ('en las traviesas', 'en los durmientes'), ('traviesas', 'durmientes'),
            ('cuestas', 'pendientes'), ('hueco', 'espacio')]
REGIONAL = {
    'es_es': [],
    'es_mx': AMERICAN + [('pulsad', 'presionad')],
    'es_ar': AMERICAN + [('pulsad', 'apretad')],
}


def english():
    """The words of each scene as the storyboards have them: its title, then its texts in the order they are asked for."""
    scenes = {}
    for name in sorted(os.listdir(SCENES)):
        source = open(SCENES + name, encoding='utf-8').read()
        found = [(m.start(), 'title', m.group(1), m.group(2)) for m in re.finditer(r'scene\.title\("([a-z_]+)",\s*' + STRING + r'\)', source)]
        found += [(m.start(), 'text', None, m.group(1))
                  for m in re.finditer(r'(?:Kit\.(?:say|chapter|warn)\([^"]*?|\.text\()\s*' + STRING, source)]
        scene = None
        for _, kind, key, words in sorted(found):
            words = words.replace('\\"', '"')
            if kind == 'title':
                scene = scenes.setdefault(key, [words])
            else:
                assert scene is not None, 'words outside a scene in ' + name
                scene.append(words)
    plugin = open(SCENES + 'CatenaryPonder.java', encoding='utf-8').read()
    scenes['tag.railway'] = [re.search(r'\.title\(' + STRING + r'\)', plugin).group(1), re.search(r'\.description\(' + STRING + r'\)', plugin).group(1)]
    return scenes


def keys(scenes):
    out = {}
    for scene, words in scenes.items():
        if scene.startswith('tag.'):
            out[KEY + scene], out[KEY + scene + '.description'] = words
            continue
        out[KEY + scene + '.header'] = words[0]
        for i, text in enumerate(words[1:], 1):
            out[KEY + scene + '.text_%d' % i] = text
    return out


def main():
    en = english()
    assert set(en) == set(SPANISH), sorted(set(en) ^ set(SPANISH))
    for scene in en:
        assert len(en[scene]) == len(SPANISH[scene]), '%s: %d texts in the scene, %d in Spanish' % (scene, len(en[scene]), len(SPANISH[scene]))
    if sys.argv[1:2] == ['check']:
        game = json.load(open(sys.argv[2], encoding='utf-8'))
        ours = keys(en)
        for key in sorted(set(game) | set(ours)):
            if game.get(key) != ours.get(key):
                print('DIFFERENT', key, '\n   game:', game.get(key), '\n   here:', ours.get(key))
        print('compared %d keys of the game with %d here' % (len(game), len(ours)))
        return
    if sys.argv[1:2] == ['show']:
        for scene in en:
            for a, b in zip(en[scene], SPANISH[scene]):
                print(a, '\n    ' + b)
        return
    for lang, swaps in [('en_us', None)] + list(REGIONAL.items()):
        words = en if swaps is None else {scene: list(texts) for scene, texts in SPANISH.items()}
        for texts in words.values() if swaps else []:
            for i, text in enumerate(texts):
                for old, new in swaps:
                    text = text.replace(old, new).replace(old.capitalize(), new.capitalize())
                texts[i] = text
        path = LANG + lang + '.json'
        raw = open(path, encoding='utf-8', newline='').read()
        old = json.loads(raw)
        again = json.dumps(old, ensure_ascii=False, indent=2) + '\n'
        assert again == raw, lang + ': the file is not written the way this writes it'
        new = {k: v for k, v in old.items() if not k.startswith(KEY)}
        new.update(keys(words))
        tmp = path + '.tmp'
        open(tmp, 'w', encoding='utf-8', newline='').write(json.dumps(new, ensure_ascii=False, indent=2) + '\n')
        os.replace(tmp, path)
        print(lang, len(old), '->', len(new), 'keys')


main()
