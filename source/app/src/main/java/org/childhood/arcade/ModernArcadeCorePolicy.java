package org.childhood.arcade;

/** Only exact reviewed new ROMs opt in. Existing games and unknown imports keep their routes. */
final class ModernArcadeCorePolicy {
    static final String LIBRARY="libfbneomodern.so";
    static boolean matches(String filename,String hash) {
        if(filename==null||hash==null)return false;
        switch(hash) {
            case "b66de9e78462e51466784a335f26361a63274c325c12aec8f44a94daec146b53":return "dmnfrnt.zip".equals(filename);
            case "f680822f88528b60bcbd41b2c8da5d7573bf0b7b17bf2a4e5d4c0e6eb55a2915":return "kov2.zip".equals(filename);
            case "e1f6b32046af8dc3e066236260842333658d9480a54729e1faef164b4013f38f":return "theglad.zip".equals(filename);
            case "dcd25d43b96c0c87ed55a0a05a867e67373a16c650c059fda38de7095890a088":return "puzzli2.zip".equals(filename);
            case "ba88cf8827af821ad64b16517cedce42d7b05c1cd563b4eb47d0ad7a8836cb59":return "photoy2k.zip".equals(filename);
            case "ff17e42bc7dddbd025c1a6f7c37993c9ce22bad880405b83d738e5a5acb70a17":return "martmast.zip".equals(filename);
            case "4fcd759284389452a049ac832e0bc540f2f697e3fe500c0472745acc65a6d14b":return "svg.zip".equals(filename);
            case "7a16d76c56237f12b50fd06d64f6036466e6a481a1b010cb88c73c733281dbec":return "ddp2c.zip".equals(filename);
            case "8ea22424f00fe189f51071853f44827a4651d430d7a3b3b366072b29304128f8":return "killbld.zip".equals(filename);
            default:return false;
        }
    }
    static String optionFor(String filename,String key,String spec,String fallback) {
        if(filename==null||!filename.endsWith(".zip")||key==null||spec==null)return fallback;
        String driver=filename.substring(0,filename.length()-4);
        if(!key.equals("fbneo-dipswitch-"+driver+"-Region_(Fake)"))return fallback;
        int separator=spec.indexOf(';');
        if(separator<0)return fallback;
        for(String value:spec.substring(separator+1).trim().split("\\|"))if(value.equals("China"))return value;
        return fallback;
    }
}
