package org.childhood.arcade;

/** A launch requirement for exact new games, never a whole-pack import restriction. */
final class ArcadeLaunchRequirement {
    static final String CAPABILITY="fbneo-modern-v1";
    static final String MESSAGE="该游戏需要街机模拟器新内核，请升级到 v2.3 或更新版本的游戏大厅后再运行。其他游戏可继续使用。";
    static String error(String filename,String hash,boolean available){
        return !available&&ModernArcadeCorePolicy.matches(filename,hash)?MESSAGE:null;
    }
}
