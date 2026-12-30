-- railplan: the track diagram of Create: Power Grid Catenary on a monitor, worked by touch.
-- See "help railplan". This file is read as bytes: letters with accents are written by their number.

local POLL = 0.5    -- how often the desk is asked, in seconds
local FRAME = 0.25  -- how often it is drawn: only the blinking changes in between
local WHOLE = 15    -- how often the tracks are asked for anew

local TEXT = {
  en = {
    title = "TRACK DIAGRAM", allAuto = "All automatic", allHand = "All by hand",
    auto = "Mode: automatic", hand = "Mode: by hand", cancel = "Cancel ", ahead = "ahead",
    left = "left", right = "right", straight = "straight on", train = "Train",
    choose = "Touch a signal (S1, S2...) to work it, or a train to see what is known of it.",
    isAuto = "%s works on its own: first come, first served.",
    isHand = "%s is by hand and at stop. Touch the number where the train is to go.",
    waiting = "%s to %d: waiting, another train has that track.",
    setting = "%s to %d: the switches are moving.",
    set = "%s to %d: way given. The switches are locked.",
    used = "%s to %d: the train is passing.",
    nowhere = "%s leads to no other signal.",
    next = "Next signal %s: %s.", noSignal = "No signal ahead.", line = "of the line",
    service = "Schedule: stop %d of %d, %s", bound = ", for %s", noService = "No schedule.",
    radio = "Radio: %d km/h", permitted = ", limit %d", braking = ", BRAKING", noRadio = "No radio: speed unknown.",
    doing = { transit = "on its way", waiting = "waiting at the station", held = "held at a signal",
      starting = "about to leave", paused = "paused", done = "finished" },
    clear = "clear", caution = "caution", stop = "stop", off = "off",
    noPower = "The desk has no power (120 V)", noDesk = "No control desk: put the computer next to it, or join them with wired modems",
    noTrack = "There is no track near", noCabinets = "No signal managers joined to this desk",
    on = "On monitor %s. Hold Ctrl+T to leave.", noMonitor = "There is no monitor %s",
    plain = "This monitor has no colours and cannot be touched: use an advanced one.",
    installed = "From now on it starts with the computer.", inTheWay = "There is a file called startup in the way.",
  },
  es = {
    title = "PUESTO DE MANDO", allAuto = "Todo autom\225tico", allHand = "Todo a mano",
    auto = "Modo: autom\225tica", hand = "Modo: a mano", cancel = "Anular ", ahead = "adelante",
    left = "izquierda", right = "derecha", straight = "recto", train = "Tren",
    choose = "Toca una se\241al (S1, S2...) para manejarla, o un tren para ver sus datos.",
    isAuto = "%s va sola: da paso por orden de llegada.",
    isHand = "%s va a mano y est\225 en rojo. Toca el n\250mero al que va el tren.",
    waiting = "%s al %d: en espera, otro tren tiene esa v\237a.",
    setting = "%s al %d: moviendo las agujas.",
    set = "%s al %d: paso dado. Agujas bloqueadas.",
    used = "%s al %d: el tren est\225 pasando.",
    nowhere = "%s no lleva a ninguna otra se\241al.",
    next = "Siguiente se\241al %s: %s.", noSignal = "Sin se\241ales por delante.", line = "de plena v\237a",
    service = "Horario: parada %d de %d, %s", bound = ", destino %s", noService = "Sin horario.",
    radio = "Radio: %d km/h", permitted = ", l\237mite %d", braking = ", FRENANDO", noRadio = "Sin radio: velocidad desconocida.",
    doing = { transit = "en marcha", waiting = "esperando en la estaci\243n", held = "detenido ante una se\241al",
      starting = "preparando la salida", paused = "en pausa", done = "terminado" },
    clear = "v\237a libre", caution = "anuncio de parada", stop = "parada", off = "apagada",
    noPower = "El puesto de mando no tiene corriente (120 V)",
    noDesk = "No hay puesto de mando: pon el ordenador al lado, o \250nelos con m\243dems de cable",
    noTrack = "No hay v\237as cerca", noCabinets = "Esta mesa no tiene gestores de se\241ales unidos",
    on = "En el monitor %s. Mant\233n Ctrl+T para salir.", noMonitor = "No hay ning\250n monitor %s",
    plain = "Este monitor no tiene colores ni se puede tocar: usa uno avanzado.",
    installed = "Desde ahora arranca solo con el ordenador.", inTheWay = "Estorba un archivo llamado startup.",
  },
}

-- --- Arguments ---

local args = { ... }
local lang = "en"
if TEXT[args[1]] then lang = table.remove(args, 1) end
local T = TEXT[lang]

if args[1] == "install" or args[1] == "instalar" then
  table.remove(args, 1)
  if fs.exists("/startup") and not fs.isDir("/startup") then
    printError(T.inTheWay)
    return
  end
  local file = fs.open("/startup/railplan.lua", "w")
  file.write(("shell.run(%q, %q%s)\n"):format("/rom/programs/railplan.lua", lang, args[1] and (", %q"):format(args[1]) or ""))
  file.close()
  print(T.installed)
end

-- --- Colours: each has a job, so that the diagram looks like the one on the desk ---

local BACK, PANEL, EDGE, FREE = colors.black, colors.gray, colors.brown, colors.lightGray
local TAKEN, SET, SETTING, WAITING = colors.red, colors.lime, colors.yellow, colors.orange
local TRAIN, AUTO, HAND, STATION = colors.white, colors.lightBlue, colors.pink, colors.purple
local OPEN, PRESSED = colors.cyan, colors.green
local PALETTE = {
  [BACK] = 0x12161B, [PANEL] = 0x262D35, [EDGE] = 0x48525D, [FREE] = 0x7C8794,
  [TAKEN] = 0xE0463A, [SET] = 0x3FD060, [SETTING] = 0xFFE04A, [WAITING] = 0xFF9A2E,
  [TRAIN] = 0xFFFFFF, [AUTO] = 0x4FC3FF, [HAND] = 0xFFC24A, [STATION] = 0xB48CFF,
  [OPEN] = 0xD0D6DC, [PRESSED] = 0x2C8F45,
}
-- Of the colours in one character only two can be shown: the ones that matter most.
local RANK = { [TRAIN] = 9, [SETTING] = 8, [WAITING] = 7, [SET] = 6, [OPEN] = 5, [TAKEN] = 4, [STATION] = 3, [FREE] = 2, [BACK] = 1 }
local BLIT = {}
for i = 0, 15 do BLIT[2 ^ i] = ("%x"):format(i) end

-- --- Where it is drawn ---

local screen, screenName
if args[1] then
  screen, screenName = peripheral.wrap(args[1]), args[1]
  if not screen or not peripheral.hasType(args[1], "monitor") then
    printError(T.noMonitor:format(args[1]))
    return
  end
  screen.setTextScale(0.5)
else
  local most = 0
  for _, name in ipairs(peripheral.getNames()) do
    if peripheral.hasType(name, "monitor") then
      local monitor = peripheral.wrap(name)
      monitor.setTextScale(0.5)
      local w, h = monitor.getSize()
      if w * h > most then screen, screenName, most = monitor, name, w * h end
    end
  end
end
if screen then
  print(T.on:format(screenName))
  if not screen.isColor() then printError(T.plain) end
else
  screen = term.current()
end

local control, plan, state, failure
local byKey, occupied = {}, {}
local standing = {}           -- the trains, by their id
local chosen, followed        -- the signal and the train that were touched
local zoom, midX, midZ = 1
local W, H, top, rows, PW, PH, tall, scale, homeX, homeZ
local buttons, shown, blink = {}, {}, false
local now = function() return os.epoch("utc") / 50 end  -- in ticks

local function toPixel(x, z)
  return math.floor((x - midX) * scale + PW / 2 + 0.5), math.floor((z - midZ) * scale + PH / 2 + 0.5)
end

local function trace(into, x0, y0, x1, y1)
  if math.max(x0, x1) < 0 or math.max(y0, y1) < 0 or math.min(x0, x1) >= PW or math.min(y0, y1) >= PH then return end
  local dx, dy = math.abs(x1 - x0), -math.abs(y1 - y0)
  local sx, sy, err = x0 < x1 and 1 or -1, y0 < y1 and 1 or -1, dx + dy
  while true do
    if x0 >= 0 and y0 >= 0 and x0 < PW and y0 < PH then into[#into + 1] = y0 * PW + x0 end
    if x0 == x1 and y0 == y1 then return end
    local twice = 2 * err
    if twice >= dy then err, x0 = err + dy, x0 + sx end
    if twice <= dx then err, y0 = err + dx, y0 + sy end
  end
end

-- A path is x, z, x, z and so on, with false twice where the track is cut: it is not drawn across the cut.
local function tracePath(path)
  local pixels = {}
  for i = 1, #path - 3, 2 do
    if path[i] and path[i + 2] then
      local x0, y0 = toPixel(path[i], path[i + 1])
      trace(pixels, x0, y0, toPixel(path[i + 2], path[i + 3]))
    end
  end
  return pixels
end

-- The pixels of the tracks do not change until the diagram is moved.
local function layout()
  W, H = screen.getSize()
  tall = H >= 30 and 3 or 1
  top, rows = tall + 1, H - 2 * tall - 2
  PW, PH = W * 2, rows * 3
  if not plan then return end
  local function bounds(list)
    local x0, x1, z0, z1 = math.huge, -math.huge, math.huge, -math.huge
    for _, piece in ipairs(list) do
      for i = 1, #(piece.path or {}) - 1, 2 do
        if piece.path[i] then
          x0, x1 = math.min(x0, piece.path[i]), math.max(x1, piece.path[i])
          z0, z1 = math.min(z0, piece.path[i + 1]), math.max(z1, piece.path[i + 1])
        end
      end
    end
    return x0, x1, z0, z1, math.max(x1 - x0, z1 - z0)
  end
  local x0, x1, z0, z1, size = bounds(plan.tracks)
  -- With the names at the ends of the tracks that were cut.
  for _, portal in ipairs(plan.portals or {}) do
    x0, x1 = math.min(x0, portal.at.x), math.max(x1, portal.at.x)
  end
  size = math.max(x1 - x0, z1 - z0)
  local a0, a1, b0, b1, worked = bounds(plan.routes)
  -- All the track, unless it is much more than what can be worked from here.
  if worked > 0 and size > 3 * worked then x0, x1, z0, z1 = a0, a1, b0, b1 end
  if x0 > x1 then return end
  homeX, homeZ = (x0 + x1) / 2, (z0 + z1) / 2
  if zoom == 1 then midX, midZ = homeX, homeZ end
  scale = math.min((PW - 14) / math.max(x1 - x0, 1), (PH - 18) / math.max(z1 - z0, 1)) * zoom
  for _, track in ipairs(plan.tracks) do track.pixels = tracePath(track.path) end
  for _, route in ipairs(plan.routes) do
    byKey[route.key] = { path = route.path, pixels = tracePath(route.path) }
  end
end

-- --- The trains: each stands in the middle of the section it is in, as on the panel of a signal box, and steps
-- --- on to the next one. Where in its section it is, the panel does not show.

local function take(told)
  local fresh = {}
  for _, train in ipairs(told) do fresh[train.id] = train end
  standing = fresh
end

-- --- Drawing ---

local function glyph(cell)
  local first, second, most = BACK, BACK, 0
  for s = 0, 5 do
    local c = cell[s] or BACK
    if (RANK[c] or 1) > (RANK[first] or 1) then first = c end
  end
  local count = {}
  for s = 0, 5 do
    local c = cell[s] or BACK
    if c ~= first then
      count[c] = (count[c] or 0) + 1
      if count[c] > most then second, most = c, count[c] end
    end
  end
  local bits = 0
  for s = 0, 4 do
    if (cell[s] or BACK) == first then bits = bits + 2 ^ s end
  end
  -- The last of the six is always of the background of the character.
  if (cell[5] or BACK) == first then return string.char(128 + 31 - bits), second, first end
  return string.char(128 + bits), first, second
end

local lines
local function put(x, y, text, fg, bg)
  local line = lines[y]
  if not line then return end
  for i = 1, #text do
    local at = x + i - 1
    if at >= 1 and at <= W then
      line.c[at], line.f[at] = text:sub(i, i), BLIT[fg]
      if bg then line.b[at] = BLIT[bg] end
    end
  end
end

local function fill(y0, y1, bg)
  for y = y0, y1 do put(1, y, (" "):rep(W), TRAIN, bg) end
end

local function button(x, y, label, fg, bg, does)
  local w = #label + 2
  for row = y, y + tall - 1 do put(x, row, (" "):rep(w), fg, bg) end
  put(x + 1, y + math.floor(tall / 2), label, fg, bg)
  if does then buttons[#buttons + 1] = { x, y, x + w - 1, y + tall - 1, does } end
  return x + w + 1
end

local function find(list, field, value)
  for _, item in ipairs(list) do
    if item[field] == value then return item end
  end
end

local function order(name, ...)
  local ok, message = pcall(control[name], ...)
  if not ok then failure = message end
  os.queueEvent("railplan_ask")
end

-- Writes a text from a row down, as far as another one: where the buttons of a signal stand, unless there are none.
local function wrap(text, y, last)
  local line = ""
  for word in text:gmatch("%S+") do
    if #line + #word + 1 > W - 2 and line ~= "" then
      put(2, y, line, TRAIN)
      y, line = y + 1, word
      if y > (last or H - tall) then return end
    else
      line = line == "" and word or line .. " " .. word
    end
  end
  put(2, y, line, TRAIN)
end

local function where(route)
  if #route.ways == 0 then return T.ahead end
  local out = {}
  for i, way in ipairs(route.ways) do out[i] = T[way] or way end
  return table.concat(out, ", ")
end

local ARROWS = { right = "\16", left = "\17", up = "\30", down = "\31" }
local LAMPS = { clear = SET, caution = SETTING, stop = TAKEN, off = EDGE }

local function drawSignal(signal, spots)
  local x, y = toPixel(signal.at.x, signal.at.z)
  local dx, dz = signal.heading.x, signal.heading.z
  -- To the right of its track, as the driver sees it.
  local cx, cy = math.floor((x - dz * 4) / 2) + 1, math.floor((y + dx * 4) / 3) + top
  if cx < 1 or cx > W or cy < top or cy >= top + rows then return end
  local arrow = math.abs(dx) >= math.abs(dz) and (dx >= 0 and "right" or "left") or (dz >= 0 and "down" or "up")
  put(cx, cy, ARROWS[arrow], LAMPS[signal.aspect] or EDGE)
  if signal.name == "" then return end
  local label = signal.name
  -- Behind it, or on the far side from its track.
  local at = (arrow == "right" or arrow == "down") and cx - #label or cx + 1
  if chosen == signal.name then
    put(at, cy, label, TRAIN, PRESSED)
  else
    put(at, cy, label, signal.automatic and AUTO or HAND)
  end
  spots[#spots + 1] = { cx, cy, signal.name }
end

local spots = {}
local function draw()
  blink = math.floor(now() / 8) % 2 == 0
  buttons, spots, lines = {}, {}, {}
  for y = 1, H do
    local line = { c = {}, f = {}, b = {} }
    for x = 1, W do line.c[x], line.f[x], line.b[x] = " ", "0", BLIT[BACK] end
    lines[y] = line
  end

  local trouble = not control and T.noDesk or state and not state.powered and T.noPower
    or plan and #plan.tracks == 0 and T.noTrack or state and #state.cabinets == 0 and T.noCabinets
  if state and plan and scale then
    local pixels = {}
    local function ink(list, colour, wide)
      for _, i in ipairs(list) do
        pixels[i] = colour
        if wide then
          if i % PW > 0 then pixels[i - 1] = colour end
          if i % PW < PW - 1 then pixels[i + 1] = colour end
          if i >= PW then pixels[i - PW] = colour end
          if i < PW * (PH - 1) then pixels[i + PW] = colour end
        end
      end
    end
    for _, track in ipairs(plan.tracks) do
      if not occupied[track.block] then ink(track.pixels, FREE) end
    end
    for _, track in ipairs(plan.tracks) do
      if occupied[track.block] then ink(track.pixels, TAKEN) end
    end
    for _, route in ipairs(state.routes) do
      local drawn = byKey[route.key]
      local colour = route.state == "set" and SET or route.state == "used" and TAKEN
        or blink and (route.state == "setting" and SETTING or route.state == "waiting" and WAITING)
      if drawn and colour then ink(drawn.pixels, colour) end
    end
    -- At a switch, the way that is closed has a gap.
    for _, s in ipairs(state.switches) do
      local x, y = toPixel(s.at.x, s.at.z)
      for pass = 1, 2 do
        for _, reverse in ipairs({ false, true }) do
          local way = reverse and s.reverseEnd or s.normalEnd
          local open = reverse == s.reverse and not s.moving
          if way and open == (pass == 2) then
            local ex, ey = toPixel(way.x, way.z)
            local piece = {}
            if open then
              trace(piece, x, y, ex, ey)
              ink(piece, s.locked and SET or OPEN)
            else
              local function part(t) return math.floor(x + (ex - x) * t + 0.5), math.floor(y + (ey - y) * t + 0.5) end
              local x0, y0 = part(0.25)
              trace(piece, x0, y0, part(0.75))
              for _, i in ipairs(piece) do pixels[i] = nil end
            end
          end
        end
      end
    end
    for _, station in ipairs(plan.stations) do
      local x, y = toPixel(station.at.x, station.at.z)
      if x >= 0 and y >= 0 and x < PW and y < PH then ink({ y * PW + x }, STATION, true) end
    end
    for _, train in pairs(standing) do
      -- A block on its track, along it: level while the way it goes is not known.
      local dx, dz = train.heading.x, train.heading.z
      if not train.heads then dx, dz = 1, 0 end
      local x, y = toPixel(train.at.x, train.at.z)
      local body = {}
      trace(body, math.floor(x - dx * 3 + 0.5), math.floor(y - dz * 3 + 0.5), math.floor(x + dx * 3 + 0.5), math.floor(y + dz * 3 + 0.5))
      ink(body, TRAIN, true)
      train.x, train.y, train.dx, train.dz = x, y, dx, dz
    end

    local cells = {}
    for i, colour in pairs(pixels) do
      local x = i % PW
      local y = (i - x) / PW
      local at = math.floor(y / 3) * W + math.floor(x / 2)
      local cell = cells[at]
      if not cell then
        cell = {}
        cells[at] = cell
      end
      cell[(y % 3) * 2 + x % 2] = colour
    end
    for at, cell in pairs(cells) do
      local line, x = lines[math.floor(at / W) + top], at % W + 1
      local char, fg, bg = glyph(cell)
      line.c[x], line.f[x], line.b[x] = char, BLIT[fg], BLIT[bg]
    end

    local plates = {}
    for _, station in ipairs(plan.stations) do
      local x, y = toPixel(station.at.x, station.at.z)
      local cx, cy = math.floor(x / 2) + 1, math.floor(y / 3) + top
      local name, track = station.name:match("^(.*%S)[%s%-_.#]+(%d%d?%a?)$")
      if not name then name, track = station.name:match("^(.*%S)[%s%-_.#]+(%a)$") end
      name = (name or station.name):upper()
      if track and cy >= top and cy < top + rows then put(cx - #track, cy - 1, track, BACK, STATION) end
      local plate = plates[name]
      if not plate then
        plate = { x = 0, y = math.huge, n = 0 }
        plates[name] = plate
      end
      plate.x, plate.y, plate.n = plate.x + cx, math.min(plate.y, cy), plate.n + 1
    end
    for name, plate in pairs(plates) do
      local cy = plate.y - (plate.n > 1 and 3 or 2)
      if cy >= top and cy < top + rows then
        put(math.floor(plate.x / plate.n + 0.5) - math.floor(#name / 2), cy, name, TRAIN, STATION)
      end
    end
    -- Where a track was cut to lay it out straight, the same letter stands at both ends: a train goes off at one and
    -- comes on at the other.
    for _, portal in ipairs(plan.portals or {}) do
      local x, y = toPixel(portal.at.x, portal.at.z)
      local cx, cy = math.floor(x / 2) + 1, math.floor(y / 3) + top
      if cy >= top and cy < top + rows and cx >= 1 and cx + #portal.name - 1 <= W then put(cx, cy, portal.name, BACK, SETTING) end
    end
    for _, signal in ipairs(state.signals) do drawSignal(signal, spots) end
    for _, train in pairs(standing) do
      local dx, dz = train.dx, train.dz
      -- Its name and no more, as on the panel of a signal box: the rest stands below when it is touched.
      local label = train.name ~= "" and train.name or T.train
      -- Over its track, or beside it where that runs up or down.
      local cx, cy = math.floor((train.x + dz * 5) / 2) + 1, math.floor((train.y - math.abs(dx) * 5) / 3) + top
      if math.abs(dx) >= math.abs(dz) then cx = cx - math.floor(#label / 2) elseif dz < 0 then cx = cx - #label + 1 end
      cx = math.max(1, math.min(W - #label + 1, cx))
      if cy >= top and cy < top + rows then
        put(cx, cy, label, followed == train.id and SETTING or TRAIN, EDGE)
        buttons[#buttons + 1] = { cx, cy, cx + #label - 1, cy, function()
          followed, chosen = followed ~= train.id and train.id or nil, nil
        end }
      end
    end
  end

  fill(1, tall, PANEL)
  if #T.title + #T.allAuto + #T.allHand + 16 <= W then put(2, 1 + math.floor(tall / 2), T.title, TRAIN) end
  fill(H - tall - 1, H, PANEL)
  if control and state and not trouble then
    local x = W - #T.allHand - 2
    button(x, 1, T.allHand, BACK, HAND, function() order("setAllAutomatic", false) end)
    x = x - #T.allAuto - 3
    button(x, 1, T.allAuto, BACK, AUTO, function() order("setAllAutomatic", true) end)
    x = x - 4
    button(x, 1, "+", TRAIN, EDGE, function() zoom = math.min(16, zoom * 1.5) layout() end)
    button(x - 4, 1, "-", TRAIN, EDGE, function() zoom = math.max(1, zoom / 1.5) layout() end)

    local signal = chosen and find(state.signals, "name", chosen)
    local says, last = T.choose
    if signal then
      says = (signal.automatic and T.isAuto or T.isHand):format(signal.name)
      local at = button(2, H - tall + 1, signal.automatic and T.auto or T.hand, BACK, signal.automatic and AUTO or HAND,
        function() order("setAutomatic", signal.name, not signal.automatic) end)
      local any
      for _, route in ipairs(state.routes) do
        if route.from == signal.name then
          any = true
          local idle, passing = route.state == "idle", route.state == "used"
          if not idle then says = T[route.state]:format(signal.name, route.number) end
          local function does()
            if idle then order("setRoute", signal.name, route.number) else order("cancelRoute", signal.name) end
          end
          at = button(at, H - tall + 1, (idle and "" or not passing and T.cancel or "") .. route.number .. ": " .. where(route),
            passing and FREE or TRAIN, idle and EDGE or passing and PANEL or PRESSED, not passing and does)
          -- The number stands on the diagram too, where the route ends.
          local path = byKey[route.key] and byKey[route.key].path
          if path and #path >= 2 then
            local x, y = toPixel(path[#path - 1], path[#path])
            local cx, cy = math.floor(x / 2) + 1, math.floor(y / 3) + top
            if cy >= top and cy < top + rows then
              put(cx - 1, cy, " " .. route.number .. " ", TRAIN, idle and blink and EDGE or PRESSED)
              if idle then buttons[#buttons + 1] = { cx - 2, cy - 1, cx + 2, cy + 1, does } end
            end
          end
        end
      end
      if not any then says = T.nowhere:format(signal.name) end
    elseif followed and standing[followed] then
      -- What the track knows of it, what its schedule says, and what it tells over the radio while an antenna hears it.
      local train = standing[followed]
      says = (train.name ~= "" and train.name or T.train) .. ". "
      if train.next then
        says = says .. T.next:format(train.next ~= "" and train.next or T.line, T[train.nextAspect] or train.nextAspect)
      else
        says = says .. T.noSignal
      end
      local service, radio = train.service, train.radio
      if service then
        says = says .. " " .. T.service:format(service.stop, service.stops, T.doing[service.doing] or service.doing)
        if service.bound ~= "" then says = says .. T.bound:format(service.bound) end
        says = says .. "."
      else
        says = says .. " " .. T.noService
      end
      if radio then
        says = says .. " " .. T.radio:format(math.floor(radio.speed + 0.5))
        if radio.permitted > 0 then says = says .. T.permitted:format(radio.permitted) end
        if radio.braking then says = says .. T.braking end
        says = says .. "."
      else
        says = says .. " " .. T.noRadio
      end
      -- No buttons with a train: its text has their rows too.
      last = H
    end
    wrap(failure or says, H - tall - 1, not failure and last or nil)
  end
  if trouble then
    local y, line = top + math.floor(rows / 2) - 1, ""
    for word in (trouble .. " \0"):gmatch("%S+") do
      if word == "\0" or #line + #word + 1 > W - 4 then
        put(math.floor((W - #line) / 2) + 1, y, line, TRAIN, TAKEN)
        y, line = y + 1, word
      else
        line = line == "" and word or line .. " " .. word
      end
    end
  end

  for y = 1, H do
    local c, f, b = table.concat(lines[y].c), table.concat(lines[y].f), table.concat(lines[y].b)
    if shown[y] ~= c .. f .. b then
      shown[y] = c .. f .. b
      screen.setCursorPos(1, y)
      screen.blit(c, f, b)
    end
  end
end

-- --- Touch ---

local function touch(x, y)
  failure = nil
  for i = #buttons, 1, -1 do
    local b = buttons[i]
    if x >= b[1] and x <= b[3] and y >= b[2] and y <= b[4] then
      b[5]()
      return
    end
  end
  if y < top or y >= top + rows or not scale then return end
  local best, name = 9, nil
  for _, spot in ipairs(spots) do
    -- A character is half as high again as it is wide.
    local away = (spot[1] - x) ^ 2 + ((spot[2] - y) * 1.5) ^ 2
    if away < best then best, name = away, spot[3] end
  end
  if name then
    chosen, followed = chosen ~= name and name or nil, nil
  elseif zoom > 1 then
    midX = midX + ((x - 0.5) * 2 - PW / 2) / scale
    midZ = midZ + ((y - top + 0.5) * 3 - PH / 2) / scale
    layout()
  else
    chosen, followed = nil, nil
  end
end

-- --- What runs at the same time ---

local function ask()
  local wholeAt = -math.huge
  while true do
    if not control then
      control = peripheral.find("railway_control") or peripheral.find("railway_manager")
    end
    if control then
      local whole = os.clock() - wholeAt > WHOLE or state and plan and state.layout ~= plan.layout
      local ok, told = pcall(whole and control.getPlan or control.getState)
      if ok and told then
        state = told
        if whole then
          plan, wholeAt = told, os.clock()
          layout()
        end
        occupied = {}
        for _, block in ipairs(told.taken) do occupied[block] = true end
        for _, route in ipairs(told.routes) do
          if not byKey[route.key] then wholeAt = -math.huge end
        end
        take(told.trains)
      elseif told == "Terminated" then
        error(told, 0)
      else
        control, plan, state = nil, nil, nil
        wholeAt = -math.huge
      end
    end
    local timer = os.startTimer(control and POLL or 2)
    repeat
      local event, id = os.pullEvent()
    until event == "railplan_ask" or event == "timer" and id == timer
  end
end

local function show()
  while true do
    draw()
    sleep(FRAME)
  end
end

local function listen()
  while true do
    local event, side, x, y = os.pullEvent()
    if event == "monitor_touch" and side == screenName or event == "mouse_click" and not screenName then
      touch(x, y)
    elseif event == "monitor_resize" and side == screenName or event == "term_resize" and not screenName then
      shown = {}
      layout()
    end
  end
end

for colour, rgb in pairs(PALETTE) do screen.setPaletteColour(colour, rgb) end
screen.setBackgroundColour(BACK)
screen.clear()
layout()
local ok, message = pcall(parallel.waitForAny, ask, show, listen)
for i = 0, 15 do screen.setPaletteColour(2 ^ i, term.nativePaletteColour(2 ^ i)) end
screen.setBackgroundColour(colors.black)
screen.setTextColour(colors.white)
screen.clear()
screen.setCursorPos(1, 1)
if not ok and message ~= "Terminated" then printError(message) end
