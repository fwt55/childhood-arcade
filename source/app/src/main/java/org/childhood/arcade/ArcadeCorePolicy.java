package org.childhood.arcade;

/** Enhanced FBA core is opt-in for exact ROMs with prior runtime evidence.
 * Unverified imports retain the bundled legacy core. This is not a driver-name allowlist. */
final class ArcadeCorePolicy {
    static boolean enhanced(String filename,String hash){
        if(filename==null||hash==null)return false;
        switch(hash){
            case "bff747c3fb05fedb3695ca0a4b391f3d8531b7785d1f0fd15b966e013e575e9e": return "wofj.zip".equals(filename);
            case "7bfba87c57ccbc3013909af16705f47023f76d39c05a5224a6a23f89c7aba32e": return "dino.zip".equals(filename);
            case "9499a6ca7a1105cef15553b20cbd4c904a753720104c0b3294253e3b0a780f54": return "captcommr1.zip".equals(filename);
            case "07c4e63561d540193d852b1de61e84e117b331ee8ef300ba48f65b7e85a8870f": return "knights.zip".equals(filename);
            case "df2ec4f41eff9eea5a4d1905478f98bb3a57e3d524eaa56ce1b4230d61e29fbc": return "ffight.zip".equals(filename);
            case "a12a8196c5b349ad6c09f86d1072b4248ad6188aa4dbf4c6e18a8df45c4ef3e7": return "punisher.zip".equals(filename);
            case "f8bb5043d6e9d3bfc55212446d51b28153ea65ab46076ad0171cc155881a509f": return "kof97.zip".equals(filename);
            case "0003243e23da835c8ee3824ce280f6b911356bf56912508e4462c7cf2ef0b7fa": return "kof98.zip".equals(filename);
            case "75862572c114e0e3a5b76052b272b3561f5623a0a00ea5428262fd47c9e24f67": return "sf2eb.zip".equals(filename);
            case "919b7ecdbdaf8ab8f167c6c963c5ca3bc3e4a0a3aed5ed77bd3b545c802d0404": return "samsho2.zip".equals(filename);
            case "cb53f54ece646b624f7505cc24fe5d8af12252d9bee719f00b84f2d88d3c8113": return "mslug.zip".equals(filename);
            case "bb76ee23e66349d3274a688c95a9116735379860d5e38fd850cb427c40fa80e3": return "mslugx.zip".equals(filename);
            case "9080cd1ed6bb18e9efe99cf9bb9ef1e385e253df5437369eeb2f05695ba7ea43": return "mslug3.zip".equals(filename);
            case "e0a417b333edcd61beb358a942f7211d026cd30d1accc447f7244a12efa38363": return "tmnt2po.zip".equals(filename);
            case "b482fb63f35dc38a736338c78a8da6f22e1d54e259ed76712e677fb4e86c8945": return "tmnt22pu.zip".equals(filename);
            case "1e98d42749c970bec63bc328eab94db6ab6d6c0bb2d51de89a43ea58d3a32aee": return "kov.zip".equals(filename);
            case "33c0f635e442f25161b3b29e054d44abd13fa022df1abf96a4aac29e30bb218c": return "orlegend.zip".equals(filename);
            case "b62f2539333bc995158db02b0a44d61091f54a31a6e22d16c74d6ba202e26346": return "simpsons2p.zip".equals(filename);
            case "89d8e1500a16ae80443a58e49a69f409899ef5f0c61f9f90fe4bd62304b8362e": return "goldnaxe.zip".equals(filename);
            case "29953b5863d6176262d32c570ef08fb83ee8aaf104990b4038550e685b5050f5": return "avsp.zip".equals(filename);
            case "28d65f5ededb0db23ca3a7e0e84229b71f9269b01abc26ca11c0d91f483d041b": return "ssridersebd.zip".equals(filename);
            case "09c4a5316091a8f2db5c57b73ef95cfee8c423f523a48c1272f4485c4e592b1b": return "mslug2t.zip".equals(filename);
            case "1409a8bae628e0d54a58eb8ce2b84eb79c034c8dcecbedc7d2f0a56f045e21d8": return "mslug3b6.zip".equals(filename);
            default:return false;
        }
    }
}
