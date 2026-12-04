import org.childhood.arcade.CoreOptionDefaults;
public final class CoreOptionDefaultsCheck {
    private static void check(String key, String spec, String expected) {
        String value = CoreOptionDefaults.select(key, spec);
        if (!expected.equals(value)) throw new AssertionError(key + ": " + value);
    }
    public static void main(String[] args) {
        check("fceumm_region", "Region; Auto|NTSC|PAL", "Auto");
        check("fceumm_sndquality", "Sound Quality; Low|High|Very High", "High");
        check("picodrive_input1", "Input; 3 button pad|6 button pad", "6 button pad");
        check("fbneo-neogeo-mode", "Mode; AES|MVS", "MVS");
        check("other_option", "Other; Very High|Low", "Very High");
        System.out.println("5 complete option values verified");
    }
}
