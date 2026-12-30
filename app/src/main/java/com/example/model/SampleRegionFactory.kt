package com.example.model

/**
 * Generates an original starter region ("Región Base") with two connected maps,
 * customizable creature slots (blank sprites ready for user art), a healer NPC,
 * and a rival trainer so the user can test-play immediately.
 */
object SampleRegionFactory {
    const val TOWN_MAP_ID = "map_villa_brotal"
    const val ROUTE_MAP_ID = "map_ruta_esmeralda"

    fun starterCreatures(userId: String, projectId: String): List<Pair<String, Creature>> = listOf(
        "cr_brotal" to Creature(
            id = "cr_brotal",
            userId = userId,
            projectId = projectId,
            name = "Brotal",
            elementType = ElementType.GRASS.key,
            hp = 48,
            attack = 46,
            defense = 48,
            speed = 44,
            moves = listOf(
                MoveData("Hoja Filo", ElementType.GRASS.key, 42, 95),
                MoveData("Placaje", ElementType.NORMAL.key, 35, 100),
                MoveData("Raíz Viva", ElementType.GRASS.key, 55, 85)
            ),
            frontSpriteBase64 = null,
            backSpriteBase64 = null,
            silhouetteId = 0,
            accentColorHex = ElementType.GRASS.hex
        ),
        "cr_brasa" to Creature(
            id = "cr_brasa",
            userId = userId,
            projectId = projectId,
            name = "Brasín",
            elementType = ElementType.FIRE.key,
            hp = 42,
            attack = 54,
            defense = 39,
            speed = 52,
            moves = listOf(
                MoveData("Ascua", ElementType.FIRE.key, 42, 95),
                MoveData("Arañazo", ElementType.NORMAL.key, 35, 100),
                MoveData("Llama Viva", ElementType.FIRE.key, 58, 85)
            ),
            frontSpriteBase64 = null,
            backSpriteBase64 = null,
            silhouetteId = 1,
            accentColorHex = ElementType.FIRE.hex
        ),
        "cr_marea" to Creature(
            id = "cr_marea",
            userId = userId,
            projectId = projectId,
            name = "Mareín",
            elementType = ElementType.WATER.key,
            hp = 50,
            attack = 44,
            defense = 50,
            speed = 42,
            moves = listOf(
                MoveData("Burbuja", ElementType.WATER.key, 42, 95),
                MoveData("Golpe Cola", ElementType.NORMAL.key, 35, 100),
                MoveData("Ola Fresca", ElementType.WATER.key, 56, 85)
            ),
            frontSpriteBase64 = null,
            backSpriteBase64 = null,
            silhouetteId = 2,
            accentColorHex = ElementType.WATER.hex
        )
    )

    fun starterMaps(userId: String, projectId: String): List<Pair<String, GameMap>> {
        val w = 16
        val h = 12

        // Town map: cozy border trees, dirt crossroad, two cottages, pond, north portal to route
        val townTiles = IntArray(w * h) { TileType.GRASS.id }
        for (x in 0 until w) {
            townTiles[x] = TileType.TREE.id
            townTiles[(h - 1) * w + x] = TileType.TREE.id
        }
        for (y in 0 until h) {
            townTiles[y * w] = TileType.TREE.id
            townTiles[y * w + (w - 1)] = TileType.TREE.id
        }
        // North path + portal
        for (y in 0..8) {
            townTiles[y * w + 7] = TileType.PATH.id
            townTiles[y * w + 8] = TileType.PATH.id
        }
        townTiles[7] = TileType.DOOR.id
        townTiles[8] = TileType.DOOR.id
        // Cross path
        for (x in 2..13) {
            townTiles[6 * w + x] = TileType.PATH.id
        }
        // Cottage left
        for (x in 2..4) {
            townTiles[2 * w + x] = TileType.ROOF.id
            townTiles[3 * w + x] = TileType.WALL.id
        }
        townTiles[4 * w + 3] = TileType.DOOR.id
        // Pond bottom-right
        for (y in 8..10) for (x in 11..13) townTiles[y * w + x] = TileType.WATER.id
        // Flowers
        townTiles[8 * w + 3] = TileType.FLOWER.id
        townTiles[8 * w + 4] = TileType.FLOWER.id
        townTiles[4 * w + 11] = TileType.FLOWER.id
        townTiles[4 * w + 12] = TileType.FLOWER.id
        // Tall grass patch near east exit
        for (y in 2..4) for (x in 11..13) townTiles[y * w + x] = TileType.TALL_GRASS.id

        val townMap = GameMap(
            id = TOWN_MAP_ID,
            userId = userId,
            projectId = projectId,
            name = "Villa Brotal",
            width = w,
            height = h,
            theme = MapTheme.TOWN.key,
            tilesCsv = GameMap.encodeTiles(townTiles),
            portals = listOf(
                Portal(fromX = 7, fromY = 0, targetMapId = ROUTE_MAP_ID, targetX = 7, targetY = 10),
                Portal(fromX = 8, fromY = 0, targetMapId = ROUTE_MAP_ID, targetX = 8, targetY = 10)
            ),
            encounters = listOf(
                EncounterRule("cr_brotal", minLevel = 2, maxLevel = 4, weight = 60),
                EncounterRule("cr_marea", minLevel = 2, maxLevel = 4, weight = 40)
            )
        )

        // Route map: tall grass meadows, stream, rival clearing, south portal back to town
        val routeTiles = IntArray(w * h) { TileType.GRASS.id }
        for (x in 0 until w) {
            routeTiles[x] = TileType.TREE.id
            routeTiles[(h - 1) * w + x] = TileType.TREE.id
        }
        for (y in 0 until h) {
            routeTiles[y * w] = TileType.TREE.id
            routeTiles[y * w + (w - 1)] = TileType.TREE.id
        }
        // Main winding path
        for (y in 2 until h) {
            routeTiles[y * w + 7] = TileType.PATH.id
            routeTiles[y * w + 8] = TileType.PATH.id
        }
        routeTiles[(h - 1) * w + 7] = TileType.DOOR.id
        routeTiles[(h - 1) * w + 8] = TileType.DOOR.id
        // Tall grass patches
        for (y in 5..9) for (x in 2..5) routeTiles[y * w + x] = TileType.TALL_GRASS.id
        for (y in 3..6) for (x in 10..13) routeTiles[y * w + x] = TileType.TALL_GRASS.id
        // Stream top-left
        for (y in 1..3) for (x in 1..5) routeTiles[y * w + x] = TileType.WATER.id
        // Flowers
        routeTiles[8 * w + 10] = TileType.FLOWER.id
        routeTiles[8 * w + 11] = TileType.FLOWER.id

        val routeMap = GameMap(
            id = ROUTE_MAP_ID,
            userId = userId,
            projectId = projectId,
            name = "Ruta Esmeralda",
            width = w,
            height = h,
            theme = MapTheme.EMERALD.key,
            tilesCsv = GameMap.encodeTiles(routeTiles),
            portals = listOf(
                Portal(fromX = 7, fromY = h - 1, targetMapId = TOWN_MAP_ID, targetX = 7, targetY = 1),
                Portal(fromX = 8, fromY = h - 1, targetMapId = TOWN_MAP_ID, targetX = 8, targetY = 1)
            ),
            encounters = listOf(
                EncounterRule("cr_brotal", minLevel = 3, maxLevel = 6, weight = 40),
                EncounterRule("cr_brasa", minLevel = 3, maxLevel = 6, weight = 30),
                EncounterRule("cr_marea", minLevel = 3, maxLevel = 6, weight = 30)
            )
        )

        return listOf(TOWN_MAP_ID to townMap, ROUTE_MAP_ID to routeMap)
    }

    fun starterTrainers(userId: String, projectId: String): List<Pair<String, Trainer>> = listOf(
        "tr_healer" to Trainer(
            id = "tr_healer",
            userId = userId,
            projectId = projectId,
            name = "Enfermera Alba",
            role = TrainerRole.HEALER.key,
            mapId = TOWN_MAP_ID,
            posX = 4,
            posY = 5,
            facing = Facing.DOWN.key,
            spriteStyle = 2,
            dialogIntro = "¡Bienvenido! Voy a curar a todo tu equipo ahora mismo.",
            dialogAfter = "¡Tus criaturas están al máximo!",
            party = emptyList()
        ),
        "tr_guide" to Trainer(
            id = "tr_guide",
            userId = userId,
            projectId = projectId,
            name = "Guía Martín",
            role = TrainerRole.NPC.key,
            mapId = TOWN_MAP_ID,
            posX = 10,
            posY = 5,
            facing = Facing.DOWN.key,
            spriteStyle = 0,
            dialogIntro = "Personaliza el sprite de cada criatura en el editor. ¡Arriba está la Ruta Esmeralda!",
            dialogAfter = "Recuerda guardar tu partida desde el menú.",
            party = emptyList()
        ),
        "tr_rival" to Trainer(
            id = "tr_rival",
            userId = userId,
            projectId = projectId,
            name = "Rival Leo",
            role = TrainerRole.TRAINER.key,
            mapId = ROUTE_MAP_ID,
            posX = 7,
            posY = 4,
            facing = Facing.DOWN.key,
            spriteStyle = 1,
            dialogIntro = "¡Al fin llegas! Veamos qué tan fuerte es tu equipo.",
            dialogAfter = "¡Vaya combate! Volveremos a enfrentarnos.",
            party = listOf(
                TrainerPartyMember("cr_brasa", 4),
                TrainerPartyMember("cr_marea", 3)
            )
        )
    )
}
