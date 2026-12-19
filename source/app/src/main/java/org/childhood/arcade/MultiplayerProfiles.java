package org.childhood.arcade;
/** Generated from assets/multiplayer-profiles.json; verified by multiplayer-profiles.test.cjs. */
public final class MultiplayerProfiles {
 private MultiplayerProfiles(){}
 public static int maxPlayers(String hash){
  if("ba42bd0756015718a2c39d2763ca25540b89f1ea98cd2c96e9d0c0fc8d5cd364".equals(hash)||"bff747c3fb05fedb3695ca0a4b391f3d8531b7785d1f0fd15b966e013e575e9e".equals(hash)||"7bfba87c57ccbc3013909af16705f47023f76d39c05a5224a6a23f89c7aba32e".equals(hash)||"07c4e63561d540193d852b1de61e84e117b331ee8ef300ba48f65b7e85a8870f".equals(hash)||"29953b5863d6176262d32c570ef08fb83ee8aaf104990b4038550e685b5050f5".equals(hash))return 3;
  if("715854225a3a724c8732618ed6f50db2de969ad275a4a025ff38ce2c6e7b89cf".equals(hash)||"9d16e6b4cbec8d998858913b158ff51057230f58fee038f912fd66006fd51720".equals(hash)||"7838c29f1eb5fe6e66ccadafd41c352d4de6966b2ec3fae33b2809ad1cb0aea3".equals(hash)||"58c194dafb45dfe3cb60c013390a78a130a73c3646b7482684d51d4bb44c7037".equals(hash)||"8e4c740be4d57f268fbe87756d25c9c2cdc2f103c0caf609fb86bda3a52421e2".equals(hash)||"7aef3b11e0d51f1f594f08e0fe62fe837b59a92e26528cdd46c00d4685aafff8".equals(hash)||"9499a6ca7a1105cef15553b20cbd4c904a753720104c0b3294253e3b0a780f54".equals(hash)||"f680822f88528b60bcbd41b2c8da5d7573bf0b7b17bf2a4e5d4c0e6eb55a2915".equals(hash)||"e1f6b32046af8dc3e066236260842333658d9480a54729e1faef164b4013f38f".equals(hash))return 4;
  return 2;
 }
 public static boolean famicomExpansion(String hash){
  return "9d16e6b4cbec8d998858913b158ff51057230f58fee038f912fd66006fd51720".equals(hash)||"7838c29f1eb5fe6e66ccadafd41c352d4de6966b2ec3fae33b2809ad1cb0aea3".equals(hash)||"58c194dafb45dfe3cb60c013390a78a130a73c3646b7482684d51d4bb44c7037".equals(hash)||"8e4c740be4d57f268fbe87756d25c9c2cdc2f103c0caf609fb86bda3a52421e2".equals(hash)||"7aef3b11e0d51f1f594f08e0fe62fe837b59a92e26528cdd46c00d4685aafff8".equals(hash)||"ba42bd0756015718a2c39d2763ca25540b89f1ea98cd2c96e9d0c0fc8d5cd364".equals(hash);
 }
 public static String option(String hash,String key,String spec,String selected){
  if(maxPlayers(hash)<=2)return selected;
  if(!(key.endsWith("_Play_Mode")||key.endsWith("-Play_Mode")||key.endsWith("_Max_Players")||key.endsWith("-Max_Players")))return selected;
  String count=String.valueOf(maxPlayers(hash));
  for(String value:spec.substring(spec.indexOf(';')+1).trim().split("\\|"))if((value.startsWith(count+" Player")||value.equals(count+"P")))return value;
  return selected;
 }
}
