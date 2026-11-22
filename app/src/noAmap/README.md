# noAmap 桩源码

`app/libs/noamap-stub.jar` 由本目录的两个类编译而来：

- `com/linyuan/app/core/AmapHolder.java`
- `com/linyuan/app/ui/AmapMapPanel.java`

它们只在**没有高德 SDK** 时使用（`app/build.gradle` 自动判断；也可显式 `-PnoAmap`）。有高德 jar 时，构建使用 `app/src/main/java/` 里的真实实现。

重新生成 jar（Windows Git Bash，`ANDROID_HOME` 指向 Android SDK）：

```bash
rm -rf /tmp/noamap-classes
mkdir -p /tmp/noamap-classes
javac -source 17 -target 17 \
  -classpath "$ANDROID_HOME/platforms/android-35/android.jar" \
  -d /tmp/noamap-classes \
  java/com/linyuan/app/core/AmapHolder.java \
  java/com/linyuan/app/ui/AmapMapPanel.java
jar cf ../../../app/libs/noamap-stub.jar -C /tmp/noamap-classes .
```

改桩的公开方法时，必须同时确认 `MainActivity`、`MapToolHandler`、`AmapHolder` 的调用点仍然编译通过（`./gradlew :app:assembleDebug -PnoAmap`）。