package com.techgenius.tvoslauncher;

/** Host JVM tests for input timing and the OEM's nonsequential optical mode mapping. */
public final class LauncherPolicyTest {
    private static int checks;
    private static void check(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        MenuTapDetector d=new MenuTapDetector();
        check(!d.down(1000,0),"first DOWN must pass to the app");
        check(d.up(1050,false)==0,"single MENU must pass to the app");
        check(d.down(1300,0),"second DOWN must be consumed");
        check(d.up(1350,false)==2,"double MENU must open recents exactly once");
        check(!d.down(1400,0),"third tap starts a new pair");
        check(d.up(1450,false)==0,"third UP must not reopen recents");
        check(!d.down(1950,0),"500 ms boundary is not a double tap");
        check(d.up(2000,true)==0,"cancelled first tap passes");
        check(!d.down(2100,0),"cancelled tap does not prime a pair");
        d.down(2300,1);check(d.up(2350,false)==0,"hold repeat must not count as a tap");
        check(!d.down(2400,0),"hold does not prime next tap");d.up(3000,false);
        check(!d.down(3100,0),"long first press does not prime next tap");d.up(3150,false);
        check(d.down(3250,0),"new second DOWN consumed");check(d.up(3300,true)==1,"cancelled second tap consumed without action");
        for(int i=0;i<4;i++)check(ProjectorPlacement.card(ProjectorPlacement.mode(i))==i,"mode roundtrip "+i);
        check(ProjectorPlacement.mode(1)==3,"ceiling front is OEM 3");
        check(ProjectorPlacement.mode(3)==2,"ceiling rear is OEM 2");
        check(ProjectorPlacement.card(99)==-1,"unknown OEM mode must not look configured");
        try{ProjectorPlacement.mode(4);throw new AssertionError("unknown card accepted");}catch(IllegalArgumentException expected){checks++;}
        System.out.println("PASS: "+checks+" policy checks");
    }
}
