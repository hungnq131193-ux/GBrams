.class public final Ldev/jason/gboardpatches/extension/rambler/GboardRamblerStockPolicy;
.super Ljava/lang/Object;
.source "GboardRamblerStockPolicy.java"


# static fields
.field public static final AD_ACTIVATION_TYPE_FLAG:Ljava/lang/String; = "ad_activation_type"

.field private static final BOOLEAN_FLAGS:Ljava/util/Set;
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "Ljava/util/Set<",
            "Ljava/lang/String;",
            ">;"
        }
    .end annotation
.end field

.field public static final ENABLE_AGENTIC_DICTATION_FLAG:Ljava/lang/String; = "enable_agentic_dictation"

.field public static final ENABLE_RAMBLER_AL_TOOLBAR_FLAG:Ljava/lang/String; = "enable_rambler_al_toolbar"

.field public static final ENABLE_RAMBLER_TOOLBAR_AT_CURSOR_POSITION_FLAG:Ljava/lang/String; = "enable_rambler_toolbar_at_cursor_position"

.field public static final FILTER_RAMBLER_CONTRIBUTED_INPUT_VIEW_SESSION_FLAG:Ljava/lang/String; = "filter_rambler_contributed_input_view_session"

.field public static final SHOW_RAMBLER_DICT_SETTINGS_FLAG:Ljava/lang/String; = "show_rambler_dict_settings"


# direct methods
.method static constructor <clinit>()V
    .registers 4

    .line 22
    new-instance v0, Ljava/util/HashSet;

    const/4 v1, 0x5

    new-array v1, v1, [Ljava/lang/String;

    const/4 v2, 0x0

    const-string v3, "show_rambler_dict_settings"

    aput-object v3, v1, v2

    const/4 v2, 0x1

    const-string v3, "filter_rambler_contributed_input_view_session"

    aput-object v3, v1, v2

    const/4 v2, 0x2

    const-string v3, "enable_rambler_toolbar_at_cursor_position"

    aput-object v3, v1, v2

    const/4 v2, 0x3

    const-string v3, "enable_rambler_al_toolbar"

    aput-object v3, v1, v2

    const/4 v2, 0x4

    const-string v3, "enable_agentic_dictation"

    aput-object v3, v1, v2

    .line 23
    invoke-static {v1}, Ljava/util/Arrays;->asList([Ljava/lang/Object;)Ljava/util/List;

    move-result-object v1

    invoke-direct {v0, v1}, Ljava/util/HashSet;-><init>(Ljava/util/Collection;)V

    .line 22
    invoke-static {v0}, Ljava/util/Collections;->unmodifiableSet(Ljava/util/Set;)Ljava/util/Set;

    move-result-object v0

    sput-object v0, Ldev/jason/gboardpatches/extension/rambler/GboardRamblerStockPolicy;->BOOLEAN_FLAGS:Ljava/util/Set;

    return-void
.end method

.method private constructor <init>()V
    .registers 1

    .line 30
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method public static isTargetFlagName(Ljava/lang/String;)Z
    .registers 2

    .line 51
    sget-object v0, Ldev/jason/gboardpatches/extension/rambler/GboardRamblerStockPolicy;->BOOLEAN_FLAGS:Ljava/util/Set;

    invoke-interface {v0, p0}, Ljava/util/Set;->contains(Ljava/lang/Object;)Z

    move-result v0

    if-nez v0, :cond_13

    const-string v0, "ad_activation_type"

    invoke-virtual {v0, p0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result p0

    if-eqz p0, :cond_11

    goto :goto_13

    :cond_11
    const/4 p0, 0x0

    return p0

    :cond_13
    :goto_13
    const/4 p0, 0x1

    return p0
.end method

.method public static maybeForceStockRouteValue(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Object;
    .registers 3

    .line 34
    invoke-static {}, Ldev/jason/gboardpatches/extension/rambler/GboardRamblerOfficialSelectionRuntime;->shouldEnableAgenticDictation()Z

    move-result v0

    if-nez v0, :cond_8

    return-object p1

    :cond_8
    invoke-static {p0, p1}, Lcom/bramsgboard/mod/GBramsRambler;->overrideFlag(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Object;

    move-result-object p1

    sget-object v0, Ldev/jason/gboardpatches/extension/rambler/GboardRamblerStockPolicy;->BOOLEAN_FLAGS:Ljava/util/Set;

    invoke-interface {v0, p0}, Ljava/util/Set;->contains(Ljava/lang/Object;)Z

    move-result v0

    if-eqz v0, :cond_17

    .line 42
    instance-of p0, p1, Ljava/lang/Boolean;

    if-eqz p0, :cond_2a

    sget-object p0, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;

    return-object p0

    .line 44
    :cond_17
    const-string v0, "ad_activation_type"

    invoke-virtual {v0, p0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result p0

    if-eqz p0, :cond_2a

    .line 45
    instance-of p0, p1, Ljava/lang/Long;

    if-eqz p0, :cond_2a

    const-wide/16 p0, 0x2

    invoke-static {p0, p1}, Ljava/lang/Long;->valueOf(J)Ljava/lang/Long;

    move-result-object p0

    return-object p0

    :cond_2a
    return-object p1
.end method
