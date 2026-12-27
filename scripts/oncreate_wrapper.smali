.method public onCreate()V
    .registers 2
    const-string v0, "onCreate:start"
    invoke-static {v0}, Ltvz/CrashLog;->mark(Ljava/lang/String;)V
    invoke-virtual {p0}, Lcom/ottplay/ottplay/MyApplication;->onCreateOrig()V
    const-string v0, "onCreate:done"
    invoke-static {v0}, Ltvz/CrashLog;->mark(Ljava/lang/String;)V
    return-void
.end method
