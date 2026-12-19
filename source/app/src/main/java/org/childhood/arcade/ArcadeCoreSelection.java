package org.childhood.arcade;

/** Internal launch policy. No setting or user action is required to select a core. */
final class ArcadeCoreSelection {
    static final class Choice {
        final String library,identity;
        Choice(String library,String identity){this.library=library;this.identity=identity;}
    }
    static Choice select(String name,String hash,boolean enhancedAvailable) {
        if(ModernArcadeCorePolicy.matches(name,hash))return new Choice(ModernArcadeCorePolicy.LIBRARY,ModernArcadeBuild.ARM32);
        if("mslugdg.zip".equals(name)||"mslug2dg.zip".equals(name)||"mslug3v.zip".equals(name)||"sf2ce.zip".equals(name)||"ssf2.zip".equals(name))
            return new Choice("libfbneo.so","fbneo-native-5a15ab447444");
        if("mslug5w.zip".equals(name)||"mslug3lw.zip".equals(name))return new Choice("libfbneo5w.so","fbneo-fc-native-a9db9b2ce5ee");
        if("mslug5dg.zip".equals(name))return new Choice("libfbneo5g.so","fbneo-5g-native-9244f6199f48");
        if("mslug3g.zip".equals(name))return new Choice("libfbneo3g.so","fbneo-3g-native-f8e7c15a91e1");
        if(enhancedAvailable&&ArcadeCorePolicy.enhanced(name,hash))return new Choice("libarcadecheats.so",ArcadeCheatBuild.ARM32);
        return new Choice("libarcade.so","fba2012-native-749e6f6079e0");
    }
}
