package org.childhood.arcade;

public final class ArcadeLaunchRequirementCheck {
    public static void main(String[] args){
        String hash="f680822f88528b60bcbd41b2c8da5d7573bf0b7b17bf2a4e5d4c0e6eb55a2915";
        if(ArcadeLaunchRequirement.error("kov2.zip",hash,false)==null)throw new AssertionError("missing core not blocked");
        if(ArcadeLaunchRequirement.error("kov2.zip",hash,true)!=null)throw new AssertionError("available core blocked");
        if(ArcadeLaunchRequirement.error("kov2.zip",hash.substring(1)+"0",false)!=null)throw new AssertionError("unverified ROM misclassified");
        if(ArcadeLaunchRequirement.error("mario.nes",hash,false)!=null)throw new AssertionError("unrelated game blocked");
        if(ArcadeLaunchRequirement.error(null,null,false)!=null)throw new AssertionError("null game classified");
        if(!ArcadeLaunchRequirement.MESSAGE.contains("v2.3"))throw new AssertionError("recovery version missing");
        System.out.println("PASS: only exact new game is blocked when capability missing; old games and supported launch unchanged");
    }
}
