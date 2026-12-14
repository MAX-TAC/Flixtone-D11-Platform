package com.projectorlauncher;

public class LogicTest {
    public static void main(String[] args) {
        int cases=0;
        for(int cols=8;cols<=10;cols++) {
            assert Logic.columns(""+cols)==cols;
            for(int n=0;n<=200;n++) for(int f=0;f<Math.max(n,1);f++) {
                int i=Logic.collapse(f,n,cols);
                assert i>=0 && i<cols && (i<n || n==0);
                assert i==f%cols;
                int next=Logic.down(f,n,cols);
                assert next>=f && (next<n || n==0);
                if(f+cols<n) assert next==f+cols;
                int rows=Logic.rows(n,cols);
                for(int cap=1;cap<=6;cap++) {
                    int row=f/cols;
                    int first=Logic.scroll(1,row,cap,rows);
                    assert first>=1 && (row==0 || (row>=first && row<first+cap));
                    if(row==0) assert Logic.scroll(20,row,cap,rows)==1;
                    cases++;
                }
            }
        }
        Logic.Hold key=new Logic.Hold();
        key.down(100,0,false); key.down(500,1,false); key.down(590,2,false);
        assert key.up(600,400,false);
        assert !key.up(900,400,false);
        key.down(900,0,false); assert !key.up(1010,400,false);
        key.down(1300,0,false); assert !key.up(1900,400,true);
        key.down(2000,0,false); key.down(2002,1,true);
        assert key.up(2003,350,false);
        key.down(2010,0,false); assert !key.up(2011,350,false);
        key.down(2100,0,false); key.down(2150,1,true); assert !key.up(2152,350,true);
        assert Logic.untilMinute(60000)==60000 && Logic.untilMinute(119999)==1;
        assert Logic.due("boot",100,110,1,2) && !Logic.due("boot",100,110,2,2);
        assert !Logic.due("1",100,200,1,2) && Logic.due("1",100,3600100,1,1);
        assert !Logic.due("off",100,99999999,1,2);
        System.out.println("OK: "+cases+" dock states, key repeat, cancel, clock and wallpaper schedule");
    }
}
