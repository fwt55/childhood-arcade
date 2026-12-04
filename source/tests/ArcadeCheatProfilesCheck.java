package org.childhood.arcade;
import org.json.*;
import java.util.*;
public final class ArcadeCheatProfilesCheck {
    interface Attempt {void run()throws Exception;}
    static void rejected(Attempt a)throws Exception{try{a.run();throw new AssertionError("accepted invalid input");}catch(java.io.IOException expected){}}
    public static void main(String[] args)throws Exception{
        final JSONObject profile=new JSONObject("{\"schema\":1,\"system\":\"arcade\",\"entries\":[{\"id\":\"lives\",\"options\":[{\"label\":\"off\",\"writes\":[]},{\"label\":\"on\",\"writes\":[[0,16757473,100]]},{\"label\":\"9\",\"writes\":[[0,16757473,9]]}]}]}");
        ArcadeCheatProfiles.validate(profile);
        if(!ArcadeCheatProfiles.writes(profile,new JSONArray().put("A:lives:1")).equals("0:ffb2e1:64"))throw new AssertionError();
        if(!ArcadeCheatProfiles.writes(profile,new JSONArray()).isEmpty())throw new AssertionError();
        for(final String command:new String[]{"A:other:1","A:lives:3","0:FFB2E1:64","A:lives:-1"})rejected(()->ArcadeCheatProfiles.writes(profile,new JSONArray().put(command)));
        rejected(()->ArcadeCheatProfiles.writes(profile,new JSONArray().put("A:lives:1").put("A:lives:2")));
        JSONObject unsafe=new JSONObject(profile.toString());unsafe.getJSONArray("entries").getJSONObject(0).getJSONArray("options").getJSONObject(0).getJSONArray("writes").put(new JSONArray("[0,1,1]"));rejected(()->ArcadeCheatProfiles.validate(unsafe));
        Map<String,String> specs=new LinkedHashMap<>();String key="fbneo-cheat-0-dino-Select_Weapon";specs.put(key,"[Cheat][dino] Select Weapon; 0 - Disabled|1 - Knife|2 - Rocket Launcher");specs.put("fbneo-neogeo-mode","Neo Geo; MVS|AES");
        JSONObject nativeProfile=ArcadeCheatProfiles.fromCoreOptions(specs);String id=nativeProfile.getJSONArray("entries").getJSONObject(0).getString("id");
        Map<String,String> on=ArcadeCheatProfiles.coreChoices(nativeProfile,new JSONArray().put("A:"+id+":2"));if(on.size()!=1||!on.get(key).equals("2 - Rocket Launcher"))throw new AssertionError();
        if(!ArcadeCheatProfiles.coreChoices(nativeProfile,new JSONArray()).get(key).equals("0 - Disabled"))throw new AssertionError();
        if(!ArcadeCheatBuild.compatible("fba2012-native-749e6f6079e0",ArcadeCheatBuild.ARM32)||ArcadeCheatBuild.compatible("fba2012-native-749e6f6079e0",ArcadeCheatBuild.ARM64)||ArcadeCheatBuild.compatible("foreign",ArcadeCheatBuild.ARM32))throw new AssertionError();
        if(ArcadeCheatProfiles.driver("../dino")||ArcadeCheatProfiles.driver("dino.zip")||!ArcadeCheatProfiles.driver("dino"))throw new AssertionError();
        if(!ArcadeCheatBuild.mayTrimLegacyPadding("fba2012-cheats-native-957ab7f48583",ArcadeCheatBuild.ARM64,272052,265298)||ArcadeCheatBuild.mayTrimLegacyPadding("fba2012-cheats-native-957ab7f48583",ArcadeCheatBuild.ARM32,272052,265298)||ArcadeCheatBuild.mayTrimLegacyPadding(ArcadeCheatBuild.ARM64,ArcadeCheatBuild.ARM64,272052,265298)||ArcadeCheatBuild.mayTrimLegacyPadding("fba2012-native-657036bd812a",ArcadeCheatBuild.ARM64,265000,265298))throw new AssertionError();
        System.out.println("PASS: native choices preserve exact values; bounded profile commands; off clears; ABI compatibility restricted; driver path validation");
    }
}
