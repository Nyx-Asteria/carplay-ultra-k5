package ioniq6.cpclimate;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/** RC7's three display modes, independent of experimental theme additions.
 * Provider availability is a contract probe, NOT native StartSession confirmation.
 * All native flags in this group are written before requesting the recipe.
 */
final class UltraProfile {
    static final long LIVI_ALL = 0x615653aee2L & ~0x4104040280L;
    private static final String[] FLAGS = {
        "cpc-ultra", "cpc-uisync", "cpc-version", "cpc-extras",
        "cpc-feat", "cpc-xfeat", "cpc-wide", "cpc-nocluster", "cpc-sync-independent"
    };
    final int mode;
    final boolean sync;

    private UltraProfile(int mode, boolean sync) {
        this.mode = mode;
        this.sync = sync;
    }

    static boolean wantsIdentity(boolean target, boolean enabled, boolean ultra, boolean sidebars) {
        return target && enabled && ultra && sidebars;
    }

    static UltraProfile select(boolean target, boolean enabled, boolean ultra, boolean sidebars,
                               boolean providerAvailable, boolean syncRequested) {
        int mode = !target || !enabled || !ultra ? 0
                : sidebars && providerAvailable ? 2 : 1;
        return new UltraProfile(mode, mode == 2 && syncRequested);
    }

    /** Withhold native application if any setting cannot be written or cleared.
     * Roll back writable members on failure; never recursively delete unexpected contents.
     * This is startup-only publication, not a cross-process identity transaction.
     */
    boolean publish(File dir) {
        if (!dir.isDirectory()) return false;
        String on = mode != 0 ? "1" : null;
        String[] values = {
            mode == 0 ? null : String.valueOf(mode), sync ? "1" : null,
            on, on, mode != 0 ? Long.toHexString(LIVI_ALL) : null, on,
            null, null, null
        };
        for (int i = 0; i < FLAGS.length; i++) {
            if (!write(new File(dir, FLAGS[i]), values[i])) {
                for (String flag : FLAGS) clear(new File(dir, flag));
                return false;
            }
        }
        return true;
    }

    private static boolean clear(File f) {
        return !f.exists() || f.delete();
    }

    private static boolean write(File f, String value) {
        if (value == null) return clear(f);
        try {
            // Remove stale file before publication; a failure must not be ignored.
            if (!clear(f)) return false;
            FileWriter writer = new FileWriter(f);
            try { writer.write(value + "\n"); }
            finally { writer.close(); }
            return true;
        } catch (IOException e) {
            clear(f);
            return false;
        }
    }
}
