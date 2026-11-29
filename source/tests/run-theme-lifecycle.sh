#!/usr/bin/env bash
# Isolated JVM test: real CPU consumer, real pinned provider API, fake platform boundary.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
api="${1:?provider API source required}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/hmgapi/hook" "$work/android/os" "$work/android/util" "$work/classes"
cat > "$work/hmgapi/hook/ModContext.java" <<'JAVA'
package hmgapi.hook;
public final class ModContext {
    public final String id="test-cpu";
    public boolean enabled=true,ultra=true,sidebars=true;
    public Object service;
    public Runnable onLookup;
    public boolean enabled(){return enabled;}
    public boolean settingBoolean(String key,boolean def){
        return "ultra_theme".equals(key)?ultra:"ultra_sidebars".equals(key)?sidebars:def;
    }
    public Object use(String provider,String name){if(onLookup!=null)onLookup.run();return service;}
    public void log(String message){}
    public void error(String message,Throwable error){}
}
JAVA
cat > "$work/android/os/SystemClock.java" <<'JAVA'
package android.os;
public final class SystemClock { public static long elapsedRealtime(){return 0;} }
JAVA
cat > "$work/android/util/Log.java" <<'JAVA'
package android.util;
public final class Log { public static int i(String tag,String message){return 0;} }
JAVA
src="$root/source/mod/src/ioniq6/cpclimate"
javac --release 8 -d "$work/classes" "$api" "$(dirname "$api")/../IdentityRegistry.java" \
  "$work/hmgapi/hook/ModContext.java" "$work/android/os/SystemClock.java" "$work/android/util/Log.java" \
  "$src/ThemeContribution.java" "$src/ThemeOwnership.java" "$src/ThemeNegotiation.java" \
  "$root/source/tests/ThemeContributionLifecycleTest.java"
java -cp "$work/classes" ioniq6.cpclimate.ThemeContributionLifecycleTest
