.method protected attachBaseContext(Landroid/content/Context;)V
    .registers 3
    const-string v0, "attachBaseContext:start"
    invoke-static {v0}, Ltvz/CrashLog;->mark(Ljava/lang/String;)V
    invoke-static {p1}, Ltvz/CrashLog;->install(Landroid/content/Context;)V
    const-string v0, "attachBaseContext:beforeSuper"
    invoke-static {v0}, Ltvz/CrashLog;->mark(Ljava/lang/String;)V
    invoke-super {p0, p1}, Landroidx/multidex/MultiDexApplication;->attachBaseContext(Landroid/content/Context;)V
    const-string v0, "attachBaseContext:done"
    invoke-static {v0}, Ltvz/CrashLog;->mark(Ljava/lang/String;)V
    return-void
.end method
