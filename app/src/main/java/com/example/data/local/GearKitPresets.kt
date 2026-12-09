package com.example.data.local

import com.example.data.model.ExpeditionGearItemEntity

data class BiomeGearKit(
    val id: String,
    val name: String,
    val subtitle: String,
    val items: List<ExpeditionGearItemEntity>
)

object GearKitPresets {

    val categories: List<String> = listOf(
        "Survival",
        "Navigation",
        "Optics & Field",
        "First Aid",
        "Shelter & Clothing",
        "Water & Food",
        "Power & Audio"
    )

    fun coreStarterKit(nowMillis: Long = System.currentTimeMillis()): List<ExpeditionGearItemEntity> = listOf(
        ExpeditionGearItemEntity(
            id = "gear_core_sos",
            name = "Satellite SOS Communicator",
            category = "Survival",
            quantity = 1,
            weightGrams = 100,
            isEssential = true,
            notes = "Verify 100% battery and active SOS beacon subscription",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 15000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_compass",
            name = "Baseplate Compass & Paper Topo Map",
            category = "Navigation",
            quantity = 1,
            weightGrams = 95,
            isEssential = true,
            notes = "Backup for GPS in dense canopy or deep canyons",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 14000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_firstaid",
            name = "Wilderness Trauma & First Aid Kit",
            category = "First Aid",
            quantity = 1,
            weightGrams = 420,
            isEssential = true,
            notes = "Tourniquet, antiseptic, pressure bandages, antihistamines",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 13000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_waterfilter",
            name = "Gravity Water Filter & Purification Tabs",
            category = "Water & Food",
            quantity = 1,
            weightGrams = 165,
            isEssential = true,
            notes = "Backflush filter prior to departure; pack 20 chlorine tabs",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 12000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_bivy",
            name = "Emergency Thermal Bivy & Whistle",
            category = "Survival",
            quantity = 1,
            weightGrams = 140,
            isEssential = true,
            notes = "High-visibility reflective bivouac for unexpected overnight",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 11000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_fire",
            name = "Ferrocerium Fire Starter & Storm Matches",
            category = "Survival",
            quantity = 1,
            weightGrams = 85,
            isEssential = true,
            notes = "Store in waterproof capsule with tinder tabs",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 10000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_headlamp",
            name = "Headlamp with Red-Light Night Mode",
            category = "Survival",
            quantity = 1,
            weightGrams = 90,
            isEssential = true,
            notes = "Red LED preserves nocturnal wildlife observation without spooking",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 9000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_multitool",
            name = "Field Multi-Tool & Fixed Knife",
            category = "Survival",
            quantity = 1,
            weightGrams = 230,
            isEssential = false,
            notes = "Pliers, blade, saw, and awl for gear repair",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 8000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_binos",
            name = "8x42 Waterproof Roof-Prism Binoculars",
            category = "Optics & Field",
            quantity = 1,
            weightGrams = 680,
            isEssential = false,
            notes = "Clean objective lenses & attach chest harness",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 7000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_notebook",
            name = "Waterproof Field Notebook & Pencil",
            category = "Optics & Field",
            quantity = 1,
            weightGrams = 110,
            isEssential = false,
            notes = "Backup transect sketches & species tallies",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 6000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_powerbank",
            name = "20,000mAh Rugged Weatherproof Power Bank",
            category = "Power & Audio",
            quantity = 1,
            weightGrams = 410,
            isEssential = true,
            notes = "USB-C fast charge cable for phone GPS & offline maps",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 5000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_windscreen",
            name = "Mic Deadcat Windscreen for Bird Calls",
            category = "Power & Audio",
            quantity = 1,
            weightGrams = 45,
            isEssential = false,
            notes = "Reduces gust noise during expedition voice memos",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 4000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_shell",
            name = "Breathable Waterproof Rain Shell",
            category = "Shelter & Clothing",
            quantity = 1,
            weightGrams = 340,
            isEssential = true,
            notes = "Earth-tone muted colors for wildlife concealment",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 3000
        ),
        ExpeditionGearItemEntity(
            id = "gear_core_rations",
            name = "High-Calorie Field Rations (48h)",
            category = "Water & Food",
            quantity = 2,
            weightGrams = 450,
            isEssential = true,
            notes = "Sealed scent-proof pouch away from sleeping area",
            biomeTag = "Core",
            createdAtMillis = nowMillis - 2000
        )
    )

    fun biomeKits(nowMillis: Long = System.currentTimeMillis()): List<BiomeGearKit> = listOf(
        BiomeGearKit(
            id = "alpine",
            name = "Alpine / High-Altitude",
            subtitle = "Insulated parka, microspikes, altitude meds & glacier goggles",
            items = listOf(
                ExpeditionGearItemEntity(
                    id = "gear_alpine_parka",
                    name = "800-Fill Insulated Down Parka",
                    category = "Shelter & Clothing",
                    quantity = 1,
                    weightGrams = 560,
                    isEssential = true,
                    notes = "Sub-zero ridge glassing insulation",
                    biomeTag = "Alpine",
                    createdAtMillis = nowMillis
                ),
                ExpeditionGearItemEntity(
                    id = "gear_alpine_spikes",
                    name = "Stainless Steel Microspikes / Crampons",
                    category = "Survival",
                    quantity = 1,
                    weightGrams = 380,
                    isEssential = true,
                    notes = "Icy scree & early-morning frozen trails",
                    biomeTag = "Alpine",
                    createdAtMillis = nowMillis + 1
                ),
                ExpeditionGearItemEntity(
                    id = "gear_alpine_goggles",
                    name = "Category-4 UV Glacier Sunglasses",
                    category = "Optics & Field",
                    quantity = 1,
                    weightGrams = 55,
                    isEssential = true,
                    notes = "Prevents snow blindness above 3,500m",
                    biomeTag = "Alpine",
                    createdAtMillis = nowMillis + 2
                ),
                ExpeditionGearItemEntity(
                    id = "gear_alpine_ams",
                    name = "Altitude Sickness Meds & Pulse Oximeter",
                    category = "First Aid",
                    quantity = 1,
                    weightGrams = 70,
                    isEssential = true,
                    notes = "Monitor SpO2 above 3,000m elevation",
                    biomeTag = "Alpine",
                    createdAtMillis = nowMillis + 3
                )
            )
        ),
        BiomeGearKit(
            id = "rainforest",
            name = "Rainforest / Cloud Forest",
            subtitle = "Leech gaiters, dry-bag optics case, silica packs & hammock net",
            items = listOf(
                ExpeditionGearItemEntity(
                    id = "gear_rain_gaiters",
                    name = "Leech Socks & Permethrin Gaiters",
                    category = "Shelter & Clothing",
                    quantity = 1,
                    weightGrams = 190,
                    isEssential = true,
                    notes = "Protects ankles in humid forest understory",
                    biomeTag = "Rainforest",
                    createdAtMillis = nowMillis
                ),
                ExpeditionGearItemEntity(
                    id = "gear_rain_drybag",
                    name = "IPX8 Optics Dry Bag + Silica Gel Packs",
                    category = "Optics & Field",
                    quantity = 1,
                    weightGrams = 145,
                    isEssential = true,
                    notes = "Prevents fungal fogging on camera & binoculars",
                    biomeTag = "Rainforest",
                    createdAtMillis = nowMillis + 1
                ),
                ExpeditionGearItemEntity(
                    id = "gear_rain_net",
                    name = "Fine-Mesh Mosquito Head Net & Repellent",
                    category = "First Aid",
                    quantity = 1,
                    weightGrams = 120,
                    isEssential = true,
                    notes = "Picaridin 20% or DEET for vector-borne protection",
                    biomeTag = "Rainforest",
                    createdAtMillis = nowMillis + 2
                )
            )
        ),
        BiomeGearKit(
            id = "savanna",
            name = "Savanna / Arid Desert",
            subtitle = "4L hydration bladder, electrolytes, UV buff & dust-sealed cover",
            items = listOf(
                ExpeditionGearItemEntity(
                    id = "gear_sav_bladder",
                    name = "4L Insulated Hydration Reservoir",
                    category = "Water & Food",
                    quantity = 1,
                    weightGrams = 240,
                    isEssential = true,
                    notes = "Minimum 1L per 2h of dry-heat transect walking",
                    biomeTag = "Savanna",
                    createdAtMillis = nowMillis
                ),
                ExpeditionGearItemEntity(
                    id = "gear_sav_electrolytes",
                    name = "Oral Rehydration & Electrolyte Packets",
                    category = "First Aid",
                    quantity = 10,
                    weightGrams = 12,
                    isEssential = true,
                    notes = "Heat-exhaustion prevention in open bushveld",
                    biomeTag = "Savanna",
                    createdAtMillis = nowMillis + 1
                ),
                ExpeditionGearItemEntity(
                    id = "gear_sav_dustcover",
                    name = "Dust-Sealed Camera Cover & Air Blower",
                    category = "Optics & Field",
                    quantity = 1,
                    weightGrams = 110,
                    isEssential = false,
                    notes = "Protects sensor during dry-season safari dust",
                    biomeTag = "Savanna",
                    createdAtMillis = nowMillis + 2
                )
            )
        ),
        BiomeGearKit(
            id = "wetlands",
            name = "Wetlands / Birding",
            subtitle = "Spotting scope, waterproof waders & floating dry-sack",
            items = listOf(
                ExpeditionGearItemEntity(
                    id = "gear_wet_scope",
                    name = "20-60x Spotting Scope & Carbon Tripod",
                    category = "Optics & Field",
                    quantity = 1,
                    weightGrams = 1650,
                    isEssential = false,
                    notes = "Distant shorebird & waterfowl identification",
                    biomeTag = "Wetlands",
                    createdAtMillis = nowMillis
                ),
                ExpeditionGearItemEntity(
                    id = "gear_wet_waders",
                    name = "Waterproof Marsh Boots / Gaiters",
                    category = "Shelter & Clothing",
                    quantity = 1,
                    weightGrams = 890,
                    isEssential = true,
                    notes = "Tidal mudflats and reedbed transects",
                    biomeTag = "Wetlands",
                    createdAtMillis = nowMillis + 1
                ),
                ExpeditionGearItemEntity(
                    id = "gear_wet_drysack",
                    name = "20L Floating Waterproof Dry Sack",
                    category = "Survival",
                    quantity = 1,
                    weightGrams = 160,
                    isEssential = true,
                    notes = "Protects electronics during boat/kayak crossings",
                    biomeTag = "Wetlands",
                    createdAtMillis = nowMillis + 2
                )
            )
        )
    )
}
