.class final Lcom/prometheus/camera/m3/M3SaveBridge;
.super Ljava/lang/Object;
.source "M3SaveBridge.java"


# annotations
.annotation system Ldalvik/annotation/MemberClasses;
    value = {
        Lcom/prometheus/camera/m3/M3SaveBridge$Save;
    }
.end annotation


# static fields
.field private static final SAVE:Ljava/lang/String; = "phoenix.m3.jpeg.save"


# direct methods
.method constructor <init>()V
    .locals 0

    .line 9
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method static install(Ljava/lang/String;Ljava/lang/ClassLoader;)V
    .locals 3

    new-instance v0, Lcom/prometheus/camera/m3/M3SaveBridge$1;
    invoke-direct {v0}, Lcom/prometheus/camera/m3/M3SaveBridge$1;-><init>()V

    sget-object v1, Lcom/prometheus/camera/m3/StockWriter;->OWNER:Ljava/lang/String;
    sget-object v2, Lcom/prometheus/camera/m3/StockWriter;->METHOD:Ljava/lang/String;

    invoke-static {p0, p1, v1, v2, v0}, Lcom/prometheus/camera/m3/BridgeDiagnostics;->install(Ljava/lang/String;Ljava/lang/ClassLoader;Ljava/lang/String;Ljava/lang/String;Lcom/prometheus/camera/m3/BridgeDiagnostics;)V

    .line 49
    const-string p0, "v16 M3 final JPEG writer hook installed"

    invoke-static {p0}, Lcom/prometheus/camera/m3/M3Runtime;->log(Ljava/lang/String;)V

    .line 50
    return-void
.end method
