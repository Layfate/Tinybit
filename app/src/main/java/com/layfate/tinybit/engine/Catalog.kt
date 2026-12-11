package com.layfate.tinybit.engine

enum class Category(val title: String) {
    OBJECT("Object"),
    FOOD("Food"),
    PLANT("Plant"),
    ANIMAL("Animal"),
    BUILDING("Building"),
    VEHICLE("Vehicle"),
    SCENE("Scene");

    /** These always get 64×64 sprites: too much detail for 32. */
    val large: Boolean get() = this == ANIMAL || this == BUILDING || this == VEHICLE || this == PLANT || this == SCENE

    /** Shiny things get a specular glint; fur and leaves do not. */
    val shiny: Boolean get() = this == OBJECT || this == FOOD || this == VEHICLE
}

data class Label(val text: String, val confidence: Float)

/** Maps image-labeling output to an item name and category. */
object Catalog {
    /**
     * Labels that never name an item: people and body parts (a hand holding the thing), materials,
     * moods, activities and photo styles. Matched against ML Kit's base label set.
     */
    private val ignored = setOf(
        // people and body parts
        "person", "dude", "baby", "crowd", "team", "crew", "groom", "bride", "grandparent", "model",
        "hand", "foot", "toe", "ear", "mouth", "hair", "skin", "nail", "muscle", "eyelash", "beard",
        "moustache", "bangs", "flesh", "smile", "laugh", "selfie", "tattoo",
        // moods, events and activities
        "fun", "cool", "love", "event", "party", "leisure", "vacation", "interaction", "competition",
        "community", "sitting", "standing", "sleep", "eating", "dance", "balance", "sports", "class",
        "school", "marriage", "graduation", "prom", "news", "fiction", "musical", "pop music", "song",
        "concert", "presentation", "race", "racing", "running", "camping", "backpacking",
        // materials, surfaces and photo styles
        "product", "pattern", "metal", "paper", "textile", "leather", "cotton", "wool", "denim",
        "glitter", "brick", "tile", "asphalt", "monochrome", "screenshot", "icon", "web page",
        "junk", "infrastructure", "construction", "flap", "strap", "pocket", "steaming", "neon",
        "watercolor paint", "mufti", "superhero", "supervillain", "joker", "superman",
        // too vague to name a single thing
        "miniature", "comics", "star", "space",
    )

    /**
     * Umbrella labels: used only when nothing more specific is confident ("Cup" beats "Tableware",
     * "Apple" beats "Fruit", "Sneakers" beats "Shoe").
     */
    private val generic = setOf(
        "tableware", "cutlery", "cookware and bakeware", "food", "fruit", "vegetable", "cuisine",
        "meal", "supper", "lunch", "fast food", "plant", "flora", "pet", "toy", "vehicle", "aircraft",
        "aviation", "building", "room", "jewellery", "outerwear", "musical instrument", "bag", "shoe",
        "insect", "bird", "flower", "animal", "furniture", "electronics", "computer",
    )

    /** The broadest umbrellas: "Fruit" beats "Food", "Flower" beats "Plant". */
    private val broadest = setOf("food", "cuisine", "meal", "plant", "flora", "vehicle", "animal", "pet", "building", "room")

    /** Nicer display nouns for labels whose raw text reads oddly on an item. */
    private val aliases = mapOf(
        "mobile phone" to "Phone", "cookware and bakeware" to "Cookware", "musical instrument" to "Instrument",
        "stuffed toy" to "Plushie", "plush" to "Plushie", "pomacentridae" to "Damselfish",
        "himalayan" to "Himalayan Cat", "ragdoll" to "Ragdoll Cat", "sphynx" to "Sphynx Cat",
        "pixie-bob" to "Pixie-bob Cat", "shikoku" to "Shikoku Dog", "cavalier" to "Spaniel",
        "cairn terrier" to "Terrier", "shetland sheepdog" to "Sheltie", "basset hound" to "Basset Hound",
        "brig" to "Brig Ship", "clipper" to "Clipper Ship", "frigate" to "Frigate", "skiff" to "Skiff",
        "mortarboard" to "Grad Cap", "centrepiece" to "Centrepiece", "subwoofer" to "Speaker",
        "odometer" to "Gauge", "sneakers" to "Sneakers", "glasses" to "Glasses", "sunglasses" to "Sunglasses",
        "television" to "TV", "flowerpot" to "Flowerpot", "lampshade" to "Lamp", "whiteboard" to "Whiteboard",
        "cabinetry" to "Cabinet", "loveseat" to "Sofa", "couch" to "Sofa", "bunk bed" to "Bunk Bed",
        "lego" to "Lego Brick", "larva" to "Caterpillar", "waterfowl" to "Duck",
    )

    private val scene = listOf(
        "sky", "sunset", "sunrise", "dusk", "dawn", "beach", "room", "landscape", "mountain", "lake",
        "sea", "ocean", "cloud", "river", "forest", "field", "night", "horizon", "road", "city",
        "street", "park", "garden", "desert", "snow", "waterfall", "coast", "shore", "skyline",
        "nature", "interior design", "bedroom", "kitchen", "living room", "stadium", "ruins",
        "canyon", "glacier", "lagoon", "valley", "hill", "volcano", "meadow", "cityscape", "space",
    )
    private val animal = listOf(
        "cat", "dog", "bird", "fish", "horse", "cattle", "cow", "pet", "insect", "butterfly", "bear",
        "rabbit", "duck", "chicken", "animal", "turtle", "frog", "lizard", "reptile", "snake",
        "hamster", "squirrel", "pig", "sheep", "goat", "monkey", "penguin", "owl", "parrot", "bee",
        "spider", "crab", "shell", "dinosaur", "deer", "fox", "lion", "tiger", "elephant", "giraffe",
        "zebra", "panda", "koala", "whale", "dolphin", "shark", "jellyfish", "pigeon", "crow",
        "shetland sheepdog", "dalmatian", "cairn terrier", "basset hound", "shikoku", "cavalier",
        "ragdoll", "sphynx", "pixie-bob", "himalayan", "gerbil", "pomacentridae", "waterfowl", "larva",
        "seal", "bull", "crocodile", "herd",
    )
    private val food = listOf(
        "food", "fruit", "vegetable", "bread", "cake", "pizza", "cookie", "dessert", "baked goods",
        "pasta", "noodle", "rice", "sushi", "sandwich", "hamburger", "cheeseburger", "hot dog",
        "donut", "doughnut", "egg", "cheese", "meat", "apple", "banana", "orange", "lemon", "grape",
        "strawberry", "cherry", "berry", "melon", "watermelon", "pineapple", "mango", "tomato",
        "carrot", "potato", "corn", "candy", "chocolate", "ice cream", "pie", "muffin", "cupcake",
        "fast food", "dish", "cuisine", "soup", "salad", "snack", "bento", "pancake", "waffle",
        "couscous", "pho", "gelato", "icing", "juice", "cola", "coffee", "cappuccino", "wine",
        "alcohol", "pasteles", "meal", "supper", "lunch",
    )
    private val plant = listOf(
        "plant", "flower", "tree", "leaf", "cactus", "houseplant", "flowerpot", "moss", "petal",
        "rose", "tulip", "sunflower", "bonsai", "succulent", "fern", "grass", "herb", "bush", "shrub",
        "mushroom", "fungus", "twig", "branch", "flora", "wreath",
    )
    private val building = listOf(
        "building", "house", "skyscraper", "tower", "church", "castle", "bridge", "temple",
        "architecture", "cathedral", "mosque", "lighthouse", "barn", "cottage", "palace", "monument",
        "home", "apartment",
    )
    private val vehicle = listOf(
        "car", "bicycle", "motorcycle", "bus", "train", "boat", "airplane", "aircraft", "truck",
        "vehicle", "wheel", "tire", "scooter", "skateboard", "ship", "helicopter", "van", "tractor",
        "bike", "jet", "rocket", "sled", "kayak", "canoe", "speedboat", "sailboat", "submarine",
        "airliner", "rickshaw", "unicycle", "brig", "clipper", "skiff", "frigate",
    )

    /**
     * The best label worth naming an item after, or null. [focused] are labels from the cut-out
     * subject alone; they describe the thing itself rather than the whole photo, so they count more.
     */
    fun bestLabel(labels: List<Label>, focused: List<Label> = emptyList()): Label? {
        data class Candidate(val label: Label, val score: Float, val specific: Boolean)
        val candidates = (labels.map { it to false } + focused.map { it to true })
            .filter { (l, isFocused) -> l.text.lowercase() !in ignored && l.confidence >= if (isFocused) 0.45f else 0.5f }
            .map { (l, isFocused) ->
                val key = l.text.lowercase()
                var score = l.confidence + if (isFocused) 0.12f else 0f
                if (categorize(l.text) != Category.OBJECT) score += 0.03f
                if (key in broadest) score -= 0.2f
                Candidate(l, score, key !in generic)
            }
        // A specific label wins over any umbrella label unless it is much less sure.
        val bestSpecific = candidates.filter { it.specific }.maxByOrNull { it.score }
        val bestGeneric = candidates.filter { !it.specific }.maxByOrNull { it.score }
        val pick = when {
            bestSpecific == null -> bestGeneric
            bestGeneric == null -> bestSpecific
            bestSpecific.score >= bestGeneric.score - 0.3f -> bestSpecific
            else -> bestGeneric
        }
        return pick?.label
    }

    /** The noun shown on the item, e.g. "Mobile phone" → "Phone", "Ragdoll" → "Ragdoll Cat". */
    fun displayNoun(label: String): String =
        aliases[label.trim().lowercase()]
            ?: label.trim().split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }

    fun categorize(label: String): Category {
        val t = label.lowercase().trim()
        val groups = listOf(
            animal to Category.ANIMAL, food to Category.FOOD, plant to Category.PLANT,
            vehicle to Category.VEHICLE, building to Category.BUILDING, scene to Category.SCENE,
        )
        // Whole-label matches first ("hot dog" is food, not an animal), then single words.
        groups.firstOrNull { (words, _) -> t in words }?.let { return it.second }
        val tokens = t.split(' ', '-')
        groups.firstOrNull { (words, _) -> tokens.any { it in words } }?.let { return it.second }
        return Category.OBJECT
    }

    fun isScene(label: String): Boolean = categorize(label) == Category.SCENE

    private val adjectives = mapOf(
        Rarity.C to listOf("Plain", "Simple", "Humble", "Everyday", "Worn", "Dusty"),
        Rarity.UC to listOf("Sturdy", "Fine", "Bright", "Trusty", "Neat", "Lucky"),
        Rarity.R to listOf("Polished", "Shining", "Keen", "Glossy", "Crystal", "Swift"),
        Rarity.SR to listOf("Enchanted", "Arcane", "Mystic", "Runed", "Charmed", "Spirit"),
        Rarity.SSR to listOf("Gilded", "Royal", "Radiant", "Golden", "Exalted", "Sunlit"),
        Rarity.LR to listOf("Legendary", "Mythic", "Ancient", "Fabled", "Heroic", "Dragon"),
        Rarity.UR to listOf("Prismatic", "Celestial", "Astral", "Eternal", "Cosmic", "Starborn"),
    )
    private val suffixes = listOf("of Dawn", "of Ages", "of Stars", "of Embers", "of Tides", "of Echoes")

    fun itemName(label: String, rarity: Rarity, seed: Long): String {
        val rng = SeededRandom(seed * 31 + rarity.ordinal)
        val noun = displayNoun(label)
        val adj = adjectives.getValue(rarity).let { it[rng.nextInt(it.size)] }
        val base = "$adj $noun"
        return if (rarity >= Rarity.LR) "$base ${suffixes[rng.nextInt(suffixes.size)]}" else base
    }

    /** Fallback names when no label is confident enough. */
    fun fallbackLabel(category: Category, seed: Long): String {
        val pool = when (category) {
            Category.SCENE -> listOf("Vista", "Landscape", "View", "Horizon")
            else -> listOf("Trinket", "Curio", "Relic", "Keepsake", "Oddity", "Thingamajig")
        }
        return pool[SeededRandom(seed).nextInt(pool.size)]
    }
}
