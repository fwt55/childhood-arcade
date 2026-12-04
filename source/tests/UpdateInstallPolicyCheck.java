package org.childhood.arcade;
public final class UpdateInstallPolicyCheck {
 static void require(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  require(UpdateInstallPolicy.useLegacyFile(21,false));require(UpdateInstallPolicy.useLegacyFile(23,false));
  require(!UpdateInstallPolicy.useLegacyFile(23,true));require(!UpdateInstallPolicy.useLegacyFile(24,false));require(!UpdateInstallPolicy.useLegacyFile(35,false));
  require(!UpdateInstallPolicy.installed(211,220));require(!UpdateInstallPolicy.installed(220,0));require(UpdateInstallPolicy.installed(220,220));require(UpdateInstallPolicy.installed(221,220));
  require(UpdateInstallPolicy.incomplete(-4).contains("空间不足"));require(!UpdateInstallPolicy.incomplete(0).contains("已取消"));require(UpdateInstallPolicy.incomplete(-7).contains("-7"));
  long apk=84518740L,nativeBytes=229501940L;
  require(UpdateInstallPolicy.beforeDownload(apk)>apk*4);
  require(UpdateInstallPolicy.beforeInstall(apk,nativeBytes)>apk+nativeBytes);
  require(UpdateInstallPolicy.beforeInstall(apk,nativeBytes)>310L*1024*1024);
  require(UpdateInstallPolicy.beforeInstall(apk,nativeBytes)<500L*1024*1024);
  System.out.println("PASS: API21/23 legacy fallback, modern URI boundary, installed-version confirmation, space/error/cancel ambiguity");
 }
}
