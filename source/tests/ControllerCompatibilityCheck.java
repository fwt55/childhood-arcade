import org.childhood.arcade.ControllerCompatibility;
public class ControllerCompatibilityCheck {
 public static void main(String[] args){
  if(!ControllerCompatibility.isGamepad(0x101,0x1000010,96,4))throw new AssertionError("keyboard-sourced pad button");
  if(!ControllerCompatibility.isGamepad(0x201,0x401,19,4))throw new AssertionError("DPAD-sourced gamepad");
  if(!ControllerCompatibility.isGamepad(0x101,0x101,100,4))throw new AssertionError("known pad button on vendor keyboard source");
  if(ControllerCompatibility.isGamepad(0x201,0x201,23,4))throw new AssertionError("TV remote must remain remote");
  for(int key=188;key<=203;key++)if(!ControllerCompatibility.isGamepad(0x101,0x101,key,4))throw new AssertionError("generic pad key "+key);
  String old="SHANWAN [old]",mouse="SHANWAN [mouse]",p2="SHANWAN [p2]";
  if(!old.equals(ControllerCompatibility.reconnectKey(mouse,new String[]{old,p2},new String[]{old},new String[]{mouse,p2})))throw new AssertionError("swapped interfaces must reuse learned profile");
  if(!mouse.equals(ControllerCompatibility.reconnectKey(mouse,new String[]{old,p2},new String[]{},new String[]{mouse,p2})))throw new AssertionError("name alone must not match");
  if(!mouse.equals(ControllerCompatibility.reconnectKey(mouse,new String[]{old,p2},new String[]{old,p2},new String[]{mouse})))throw new AssertionError("ambiguous siblings must not match");
  if(!mouse.equals(ControllerCompatibility.reconnectKey(mouse,new String[]{old},new String[]{old},new String[]{old,mouse})))throw new AssertionError("connected player must not be stolen");
  if(!old.equals(ControllerCompatibility.reconnectKey(old,new String[]{old,p2},new String[]{p2},new String[]{old})))throw new AssertionError("known profile stays exact");
  System.out.println("ControllerCompatibility: 20 Android event classification and 5 reconnect identity scenarios passed");
 }
}
