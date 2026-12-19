package org.childhood.arcade;

import java.nio.file.Files;
import java.nio.file.Paths;
import org.json.*;

public final class ArcadeCoreSelectionCheck {
    private static void need(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        JSONArray old=new JSONArray(new String(Files.readAllBytes(Paths.get(args[0])),"UTF-8"));
        JSONArray incoming=new JSONArray(new String(Files.readAllBytes(Paths.get(args[1])),"UTF-8"));
        int oldCount=0,newCount=0;
        for(int i=0;i<old.length();i++) {
            JSONObject g=old.getJSONObject(i);
            String system=g.optString("system","nes");
            if(system.equals("nes")||system.equals("gba")||system.equals("md")||system.equals("sfc"))continue;
            String name=g.getString("path");name=name.substring(name.lastIndexOf('/')+1);
            String hash=g.getString("hash"),engine=g.getString("nativeEngineId");
            ArcadeCoreSelection.Choice choice=ArcadeCoreSelection.select(name,hash,true);
            String expected=ArcadeCorePolicy.enhanced(name,hash)?ArcadeCheatBuild.ARM32:engine;
            need(choice.identity.equals(expected),"old engine changed: "+g.getString("id"));
            need(!choice.library.equals(ModernArcadeCorePolicy.LIBRARY),"old game migrated without approval");
            if(ArcadeCorePolicy.enhanced(name,hash)) {
                need(choice.library.equals("libarcadecheats.so"),"enhanced old core lost");
                need(ArcadeCoreSelection.select(name,hash,false).library.equals("libarcade.so"),"legacy fallback changed");
            }
            oldCount++;
        }
        need(oldCount==32,"old arcade baseline incomplete");
        for(int i=0;i<incoming.length();i++) {
            JSONObject g=incoming.getJSONObject(i);
            if(!g.getBoolean("chineseContentSampleVerified"))continue;
            String name=g.getString("id")+".zip",hash=g.getString("sha256");
            ArcadeCoreSelection.Choice choice=ArcadeCoreSelection.select(name,hash,true);
            need(choice.library.equals(ModernArcadeCorePolicy.LIBRARY),"new game not routed: "+name);
            need(choice.identity.equals(ModernArcadeBuild.ARM32),"new engine identity mismatch");
            need(!ArcadeCoreSelection.select("renamed.zip",hash,true).library.equals(ModernArcadeCorePolicy.LIBRARY),"wrong name trusted");
            String mutated=(hash.charAt(0)=='0'?"1":"0")+hash.substring(1);
            need(!ArcadeCoreSelection.select(name,mutated,true).library.equals(ModernArcadeCorePolicy.LIBRARY),"wrong ROM trusted");
            String key="fbneo-dipswitch-"+g.getString("id")+"-Region_(Fake)";
            need(ModernArcadeCorePolicy.optionFor(name,key,"Region; World|China|Taiwan","World").equals("China"),"Chinese region not selected");
            need(ModernArcadeCorePolicy.optionFor(name,key,"Region; World|Taiwan","World").equals("World"),"unsupported option invented");
            need(ModernArcadeCorePolicy.optionFor(name,"other", "Region; World|China","World").equals("World"),"unrelated option changed");
            newCount++;
        }
        need(newCount==9,"new ROM review incomplete");
        need(!ModernArcadeCorePolicy.matches(null,null),"null identity trusted");
        need(!ArcadeCoreSelection.select("kovsh.zip",new String(new char[64]).replace('\0','0'),true).library.equals(ModernArcadeCorePolicy.LIBRARY),"unverified issue ROM migrated");
        need(NativeCoreIdentity.arm64(ModernArcadeCorePolicy.LIBRARY).equals(ModernArcadeBuild.ARM64),"ARM64 identity mismatch");
        need(!NativeCoreIdentity.stateCompatible(ModernArcadeBuild.ARM32,ModernArcadeBuild.ARM64,"unused"),"cross ABI state silently accepted");
        need(!NativeCoreIdentity.stateCompatible(ArcadeCheatBuild.ARM32,ModernArcadeBuild.ARM32,"unused"),"old-core state silently migrated");
        need(!NativeCoreIdentity.batteryCompatible(ArcadeCheatBuild.ARM32,ModernArcadeBuild.ARM32),"old battery format silently migrated");
        System.out.println("32 old routes retained; 9 reviewed new ROMs selected automatically; altered identities rejected; Chinese options and state isolation passed");
    }
}
