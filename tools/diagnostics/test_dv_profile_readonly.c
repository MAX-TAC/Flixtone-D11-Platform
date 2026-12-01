/* Host-only behavioral tests; never opens a device. */
#include <assert.h>
#include <errno.h>
#include <fcntl.h>
#include <stdarg.h>
#include <stdint.h>
#include <string.h>
static int mode,calls,closes;
static int probe_open(const char *path,int flags) {
    calls++;
    assert(strcmp(path,"/dev/mik!video")==0);
    assert((flags&O_ACCMODE)==O_RDONLY && (flags&O_NONBLOCK) && (flags&O_CLOEXEC));
    if(mode==1){errno=EACCES;return -1;}
    return 17;
}
static int probe_ioctl(int fd,unsigned long request,void *data) {
    calls++;
    assert(fd==17 && request==0xc01415abUL);
    /* Check the outer MI envelope independently of the production definition. */
    uint16_t size;
    uint64_t address;
    memcpy(&size,data,2);
    memcpy(&address,(char *)data+8,8);
    assert(size==20 && address!=0);
    for(int i=2;i<8;i++)assert(((unsigned char *)data)[i]==0);
    uint32_t *p=(uint32_t *)(uintptr_t)address;
    for(int i=0;i<5;i++)assert(p[i]==0);
    if(mode==2){errno=ENOTTY;return -1;}
    if(mode==3)return 4; /* Backend not-initialized, not a zero mask success. */
    if(mode==0)p[1]=0x730;
    return 0;
}
static int probe_close(int fd){assert(fd==17);closes++;return 0;}
#define DV_PROFILE_TEST
#include "dv_profile_readonly.c"
int main(void) {
    for(mode=0;mode<5;mode++) {
        calls=closes=0;
        struct result out=inspect_profiles();
        assert(calls==(mode==1?1:2));
        assert(closes==(mode==1?0:1));
        if(mode==0)assert(out.rc==0 && out.query.supported_profiles==0x730 && out.error==0);
        if(mode==1)assert(!out.opened && out.rc==-1 && out.error==EACCES);
        if(mode==2)assert(out.opened && out.rc==-1 && out.error==ENOTTY);
        if(mode==3)assert(out.opened && out.rc==4 && out.error==0);
        if(mode==4)assert(out.rc==0 && out.query.supported_profiles==0 && out.error==0);
    }
    puts("PASS: success/nonzero mask, access denied, syscall failure, backend refusal, zero mask; fixed read ABI and fd cleanup");
}
