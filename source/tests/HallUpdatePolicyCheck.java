package org.childhood.arcade;
import android.content.pm.*;
public final class HallUpdatePolicyCheck {
 static PackageInfo info(String name,int code,byte signature){PackageInfo i=new PackageInfo();i.packageName=name;i.versionCode=code;i.signatures=new Signature[]{new Signature(new byte[]{signature})};return i;}
 static void reject(PackageInfo next,PackageInfo old)throws Exception{try{HallUpdates.validateArchive(next,old,old.packageName);throw new AssertionError("invalid APK accepted");}catch(java.io.IOException expected){}}
 public static void main(String[] args)throws Exception{PackageInfo current=info("org.childhood.arcade.v2test",201,(byte)1);HallUpdates.validateArchive(info(current.packageName,202,(byte)1),current,current.packageName);reject(null,current);reject(info("org.childhood.arcade",202,(byte)1),current);reject(info(current.packageName,201,(byte)1),current);reject(info(current.packageName,200,(byte)1),current);reject(info(current.packageName,202,(byte)2),current);PackageInfo unsigned=info(current.packageName,202,(byte)1);unsigned.signatures=null;reject(unsigned,current);System.out.println("PASS: same-package newer signed APK policy; null, formal package, equal/older, wrong signature and unsigned rejected. JVM policy only, no system installer.");}
}
