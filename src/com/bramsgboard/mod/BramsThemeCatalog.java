package com.bramsgboard.mod;

/** Localized Vietnamese catalog for 248 themes, 23 collections, and 18 keycap profiles. */
public final class BramsThemeCatalog {
    private BramsThemeCatalog() {}

    public static final int COUNT = 248;

    public static final String[] SHAPE_IDS = {
        "braun", "sculpted", "round", "low", "chiclet", "spherical", "flat", "retro", "cherry", "sa", "dsa", "mt3", "pill", "gloss", "xda", "oem", "kat", "studio"
    };

    public static final String[] SHAPE_NAMES = {
        "Brams (Braun)", "Điêu khắc (Sculpted)", "Tròn máy chữ (Round)", "Thấp (Low-profile)", "Phẳng (Chiclet)", "Cầu lõm (Spherical)", "Siêu phẳng (Flat)", "Cổ điển (Retro)", "Cherry MX", "Cao cổ điển (SA)", "Đồng nhất (DSA)", "Lõm sâu (MT3)", "Viên thuốc (Pill)", "Bóng gương (Gloss)", "Mặt rộng (XDA)", "Tiêu chuẩn (OEM)", "Mượt trung (KAT)", "Studio"
    };

    public static final String[] COLL_IDS = {
        "vietnam", "base", "supimpa", "gamer", "minimal", "cute", "multicolor", "retro", "nature", "gradient", "monocolor", "rupture", "classic", "fruits", "arcana", "halloween", "redstar", "pocket", "charm", "christmas", "morph", "pride", "special"
    };

    public static final String[] COLL_NAMES = {
        "Việt Nam", "Cơ bản (Brams)", "Supimpa", "Gamer", "Tối giản", "Dễ thương", "Nhiều màu", "Retro", "Thiên nhiên", "Chuyển sắc (Gradient)", "Một màu", "Phá cách", "Cổ điển", "Trái cây", "Arcana", "Halloween", "Red Star", "Pocket Classics", "Charm", "Giáng sinh", "Morph (Neumorphic)", "Cầu vồng & Tự hào", "Đặc biệt (Wear)"
    };

    public static final String[] IDS = {
        "material_you", "braun", "blue", "green", "yellow", "red",
        "sand", "olive", "pink", "mono", "classic", "rose",
        "botanical", "laser", "nord", "purple", "carbon", "miami",
        "navy", "lavender", "samurai", "terminal", "coffee", "supimpa",
        "supimpa2", "supimpa2_ice", "supimpa2_smoke", "supimpa2_navy", "supimpa2_purple", "supimpa2_mint",
        "supimpa2_lagoon", "supimpa2_celeste", "supimpa2_lilac", "supimpa2_flamingo", "supimpa2_pistachio", "supimpa2_cobalt",
        "supimpa2_jade", "supimpa2_magenta", "supimpa2_crimson", "supimpa2_atlantic", "supimpa2_ultraviolet", "supimpa2_nebula",
        "supimpa2_boreal", "supimpa2_sidereal", "supimpa2_pulsar", "supimpa2_quasar", "supimpa2_cosmos", "gamemode",
        "dusk", "relief", "prism", "fog", "master", "fjord",
        "ignition", "ignition_dark", "ignition_oled", "sundae", "cottoncandy", "bubblegum",
        "sweetheart", "sweetheart_oled", "bubblegum_oled", "pomodoro", "cabana", "riviera",
        "confetti", "confetti_oled", "paleta", "paleta_oled", "orbit", "orbit_oled",
        "disco", "arcade", "arcade_oled", "mocha", "dune", "petrol",
        "sage", "sage_oled", "farm", "citrus", "autumn", "tide",
        "tide_oled", "ice", "grad_aurora", "grad_peach", "grad_lemonade", "grad_petal",
        "grad_wisteria", "grad_cherry", "grad_mirage", "grad_reef", "grad_jungle", "grad_orchid",
        "grad_galaxy", "grad_glow", "grad_mirage_oled", "grad_reef_oled", "grad_jungle_oled", "grad_orchid_oled",
        "grad_galaxy_oled", "grad_glow_oled", "ruby", "ruby_light", "ruby_oled", "sapphire",
        "sapphire_light", "sapphire_oled", "emerald", "emerald_light", "emerald_oled", "topaz",
        "topaz_light", "topaz_oled", "rosequartz", "rosequartz_light", "rosequartz_oled", "amethyst",
        "amethyst_light", "amethyst_oled", "turquoise", "turquoise_light", "turquoise_oled", "peridot",
        "peridot_light", "peridot_oled", "coral", "coral_light", "coral_oled", "onyx",
        "onyx_nacre", "onyx_oled", "refinement", "macrodata", "unibody", "redline",
        "redline_oled", "goldnight", "office", "typewriter", "admiral", "coconut",
        "melon", "berries", "avocado", "papaya", "banana", "opus_magnum",
        "sator", "emerald_tablet", "hw_pumpkin", "hw_graveyard", "hw_witch", "hw_mummy",
        "hw_frankenstein", "st_star", "st_snow", "st_poster", "ex_onyx_gold", "ex_onyx_chrome",
        "ex_pearl", "ex_graphite_copper", "ex_onyx_plain", "ex_pearl_plain", "ex_navy_silver", "ex_bordeaux_gold",
        "ex_ivory_bronze", "ex_green_brass", "ex_ice_silver", "ex_mint_steel", "ex_rose_rosegold", "ex_lavender_titanium",
        "ex_petrol_rosecopper", "ex_plum_whitegold", "ex_cobalt_chrome", "ex_crimson_silver", "ex_night_steel", "ex_abyss_rosecopper",
        "ex_eclipse_whitegold", "ex_pitch_titanium", "fe_lipstick", "fe_powder", "fe_pearl", "fe_polish",
        "fe_peony", "fe_blossom", "fe_lace", "fe_satin", "fe_knit", "xm_pine",
        "xm_snow", "xm_wreath", "xm_noel", "xm_candy", "xm_gift", "morph",
        "morph_mist", "morph_graphite", "morph_charcoal", "morph_mint", "morph_aqua", "morph_sky",
        "morph_lavender", "morph_rose", "morph_lime", "morph_night", "morph_petrol", "morph_forest",
        "morph_plum", "morph_wine", "morph_indigo", "morph_midnight", "morph_abyss", "morph_emerald",
        "morph_eggplant", "morph_garnet", "morph_eclipse", "morph_pitch", "morph_ink", "morph_obsidian",
        "morph_asphalt", "morph_lead", "morph_slate", "lg_fitinha", "lg_sombrinha", "lg_arco",
        "lg_trans", "lg_bi", "lg_lesb", "lg_nb", "lg_pan", "keybill",
        "eanasir", "garden",
        "vn_sen", "vn_gom", "vn_lua", "vn_sonmai", "vn_hoian", "vn_halong",
        "vn_ruong", "vn_caphe", "vn_muine", "vn_tet", "vn_hue", "vn_dongho"
    };

    public static final String[] NAMES = {
        "Material You (Theo hình nền)", "Brams", "Xanh dương", "Xanh lá",
        "Vàng", "Đỏ", "Cát", "Ô liu",
        "Hồng", "Đơn sắc", "Cổ điển", "Rosé",
        "Thực vật", "Laser", "Bắc Âu", "Tím",
        "Carbon", "Miami", "Xanh hải quân", "Oải hương",
        "Samurai", "Terminal", "Cà phê", "Supimpa",
        "Supimpa 2.0", "Supimpa 2.0 Ice", "Supimpa 2.0 Smoke", "Supimpa 2.0 Navy",
        "Supimpa 2.0 Purple", "Supimpa 2.0 Mint", "Supimpa 2.0 Lagoon", "Supimpa 2.0 Celeste",
        "Supimpa 2.0 Lilac", "Supimpa 2.0 Flamingo", "Supimpa 2.0 Pistachio", "Supimpa 2.0 Cobalt",
        "Supimpa 2.0 Jade", "Supimpa 2.0 Magenta", "Supimpa 2.0 Crimson", "Supimpa 2.0 Atlantic",
        "Supimpa 2.0 Ultraviolet", "Supimpa 2.0 Nebula", "Supimpa 2.0 Boreal", "Supimpa 2.0 Sidereal",
        "Supimpa 2.0 Pulsar", "Supimpa 2.0 Quasar", "Supimpa 2.0 Cosmos", "Game Mode",
        "Hoàng hôn", "Địa hình", "Lăng kính", "Sương mù",
        "Ông chủ", "Vịnh hẹp", "Đánh lửa", "Đánh lửa Tối",
        "Đánh lửa OLED", "Sundae", "Kẹo bông", "Kẹo cao su",
        "Người thương", "Người thương OLED", "Kẹo cao su OLED", "Pomodoro",
        "Cabana", "Riviera", "Hoa giấy", "Hoa giấy OLED",
        "Bảng màu", "Bảng màu OLED", "Quỹ đạo", "Quỹ đạo OLED",
        "Disco 70", "Arcade", "Arcade OLED", "Mocha",
        "Đồi cát", "Xanh dầu", "Xô thơm", "Xô thơm OLED",
        "Mùa gặt", "Cam quýt", "Mùa thu", "Thủy triều",
        "Thủy triều OLED", "Băng", "Cực quang", "Đào tiên",
        "Nước chanh", "Cánh hoa", "Hoa tử đằng", "Anh đào",
        "Ảo ảnh", "Rạn san hô", "Rừng nhiệt đới", "Hoa phong lan",
        "Ngân hà", "Hào quang", "Ảo ảnh OLED", "Rạn san hô OLED",
        "Rừng nhiệt đới OLED", "Hoa phong lan OLED", "Ngân hà OLED", "Hào quang OLED",
        "Hồng ngọc", "Hồng ngọc Sáng", "Hồng ngọc OLED", "Lam ngọc",
        "Lam ngọc Sáng", "Lam ngọc OLED", "Ngọc lục bảo", "Ngọc lục bảo Sáng",
        "Ngọc lục bảo OLED", "Hoàng ngọc", "Hoàng ngọc Sáng", "Hoàng ngọc OLED",
        "Thạch anh hồng", "Thạch anh hồng Sáng", "Thạch anh hồng OLED", "Thạch anh tím",
        "Thạch anh tím Sáng", "Thạch anh tím OLED", "Ngọc lam", "Ngọc lam Sáng",
        "Ngọc lam OLED", "Peridot", "Ngọc ô liu Sáng", "Ngọc ô liu OLED",
        "San hô", "San hô Sáng", "San hô OLED", "Mã não đen",
        "Xà cừ ngọc trai", "Mã não đen OLED", "Tinh chỉnh", "Macrodata",
        "Unibody", "Vạch đỏ", "Vạch đỏ OLED", "Đêm vàng",
        "Văn phòng", "Máy đánh chữ", "Đô đốc", "Dừa",
        "Dưa lưới", "Quả mọng", "Bơ", "Đu đủ",
        "Chuối", "Opus Magnum", "Sator", "Phiến Ngọc Lục Bảo",
        "Pumpkin", "Graveyard", "Witch", "Mummy",
        "Frankenstein", "Star", "Freedom", "Poster",
        "Onyx & Gold", "Onyx & Chrome", "Pearl & Champagne", "Graphite & Copper",
        "Onyx", "Pearl", "Navy & Silver", "Bordeaux & Gold",
        "Ivory & Bronze", "Forest Green & Brass", "Ice & Silver", "Mint & Brushed Silver",
        "Rose & Rose Gold", "Lavender & Titanium", "Petrol & Rose Copper", "Plum & White Gold",
        "Cobalt & Chrome", "Crimson & Silver", "Night & Brushed Silver", "Abyss & Rose Copper",
        "Eclipse & White Gold", "Pitch & Titanium", "Lipstick", "Face Powder",
        "Pearl", "Nail Polish", "Peony", "Blossom",
        "Lace", "Satin", "Rosé Knit", "Thông Giáng sinh",
        "Tuyết đầu mùa", "Vòng nguyệt quế", "Ông già Noel", "Kẹo gậy Giáng sinh",
        "Hộp quà", "Morph Trắng", "Morph Sương mù", "Morph Than chì",
        "Morph Than đen", "Morph Bạc hà", "Morph Nước biển", "Morph Bầu trời",
        "Morph Oải hương", "Morph Hoa hồng", "Morph Chanh xanh", "Morph Đêm tối",
        "Morph Xăng dầu", "Morph Rừng sâu", "Morph Mận chín", "Morph Rượu vang",
        "Morph Chàm", "Morph Nửa đêm", "Morph Vực thẳm", "Morph Ngọc lục bảo",
        "Morph Tím cà", "Morph Ngọc hồng lựu", "Morph Nhật thực", "Morph Đen tuyền",
        "Morph Mực đen", "Morph Đá vỏ chai", "Morph Nhựa đường", "Morph Chì xám",
        "Morph Đá phiến", "Ruy băng", "Ô dù sắc màu", "Cầu vồng",
        "Trans", "Bisexual", "Lesbian", "Non-binary",
        "Pan", "Key Bill", "Ea-nasir Fine Copper", "Khu vườn hoang",
        "Sen hồng", "Gốm Bát Tràng", "Lụa Hà Đông", "Sơn mài",
        "Phố cổ Hội An", "Vịnh Hạ Long", "Ruộng bậc thang", "Cà phê sữa đá",
        "Hoàng hôn Mũi Né", "Mai vàng ngày Tết", "Áo dài tím Huế", "Tranh Đông Hồ"
    };

    public static final String[] THEME_COLLS = {
        "base", "base", "base", "base", "base", "base",
        "base", "base", "base", "base", "base", "base",
        "base", "base", "base", "base", "base", "base",
        "base", "base", "base", "base", "base", "supimpa",
        "supimpa", "supimpa", "supimpa", "supimpa", "supimpa", "supimpa",
        "supimpa", "supimpa", "supimpa", "supimpa", "supimpa", "supimpa",
        "supimpa", "supimpa", "supimpa", "supimpa", "supimpa", "supimpa",
        "supimpa", "supimpa", "supimpa", "supimpa", "supimpa", "gamer",
        "gamer", "gamer", "gamer", "minimal", "minimal", "minimal",
        "minimal", "minimal", "minimal", "cute", "cute", "cute",
        "cute", "cute", "cute", "cute", "multicolor", "multicolor",
        "multicolor", "multicolor", "multicolor", "multicolor", "multicolor", "multicolor",
        "multicolor", "retro", "retro", "retro", "retro", "retro",
        "nature", "nature", "nature", "nature", "nature", "gradient",
        "gradient", "gradient", "gradient", "gradient", "gradient", "gradient",
        "gradient", "gradient", "gradient", "gradient", "gradient", "gradient",
        "gradient", "gradient", "gradient", "gradient", "gradient", "gradient",
        "gradient", "gradient", "monocolor", "monocolor", "monocolor", "monocolor",
        "monocolor", "monocolor", "monocolor", "monocolor", "monocolor", "monocolor",
        "monocolor", "monocolor", "monocolor", "monocolor", "monocolor", "monocolor",
        "monocolor", "monocolor", "monocolor", "monocolor", "monocolor", "monocolor",
        "monocolor", "monocolor", "monocolor", "monocolor", "monocolor", "monocolor",
        "monocolor", "monocolor", "rupture", "rupture", "classic", "classic",
        "classic", "classic", "classic", "classic", "classic", "fruits",
        "fruits", "fruits", "fruits", "fruits", "fruits", "arcana",
        "arcana", "arcana", "halloween", "halloween", "halloween", "halloween",
        "halloween", "redstar", "redstar", "redstar", "pocket", "pocket",
        "pocket", "pocket", "pocket", "pocket", "pocket", "pocket",
        "pocket", "pocket", "pocket", "pocket", "pocket", "pocket",
        "pocket", "pocket", "pocket", "pocket", "pocket", "pocket",
        "pocket", "pocket", "charm", "charm", "charm", "charm",
        "charm", "charm", "charm", "charm", "charm", "christmas",
        "christmas", "christmas", "christmas", "christmas", "christmas", "morph",
        "morph", "morph", "morph", "morph", "morph", "morph",
        "morph", "morph", "morph", "morph", "morph", "morph",
        "morph", "morph", "morph", "morph", "morph", "morph",
        "morph", "morph", "morph", "morph", "morph", "morph",
        "morph", "morph", "morph", "pride", "pride", "pride",
        "pride", "pride", "pride", "pride", "pride", "special",
        "special", "special",
        "vietnam", "vietnam", "vietnam", "vietnam", "vietnam", "vietnam",
        "vietnam", "vietnam", "vietnam", "vietnam", "vietnam", "vietnam"
    };
}
