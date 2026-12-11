/* Exact8054 MI_VIDEO DV-info getter. No SDK/library init, codec or settings writes.
 * Run only during an agreed idle diagnostic session: even getters take driver locks.
 * This is a fixed read operation, not a general ioctl/driver command interface.
 */
#include <errno.h>
#include <fcntl.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <sys/ioctl.h>
#include <unistd.h>

struct dv_query {
    uint32_t selector;
    uint32_t supported_profiles;
    uint32_t requested_profile;
    uint32_t supported_level;
    uint32_t reserved;
};
_Static_assert(sizeof(struct dv_query)==20,"MI ABI must be exactly 20 bytes");
_Static_assert(offsetof(struct dv_query,requested_profile)==8,"MI profile offset");
#define DV_GET_INFO_REQUEST 0xc01415abUL
/* libmi3 ioctl_wrapper@0x37d78 passes this 16-byte envelope, not query itself.
 * The fixed-width 64-bit address keeps the envelope identical on ARM32/ARM64. */
struct mi_envelope {
    uint16_t payload_size;
    uint16_t reserved16;
    uint32_t reserved32;
    uint64_t payload_address;
};
_Static_assert(sizeof(struct mi_envelope)==16,"MI ioctl envelope ABI");
_Static_assert(offsetof(struct mi_envelope,payload_address)==8,"MI address offset");
_Static_assert(_IOC_SIZE(DV_GET_INFO_REQUEST)==sizeof(struct dv_query),"MI payload size");

#ifndef DV_PROFILE_TEST
#define probe_open open
#define probe_ioctl ioctl
#define probe_close close
#endif

struct result {int opened;int rc;int error;struct dv_query query;};
static struct result inspect_profiles(void) {
    struct result out={0};
    out.rc=-1;
    int fd=probe_open("/dev/mik!video",O_RDONLY|O_CLOEXEC|O_NONBLOCK);
    if(fd<0){out.error=errno;return out;}
    out.opened=1;
    struct mi_envelope envelope={0};
    envelope.payload_size=sizeof(out.query);
    envelope.payload_address=(uint64_t)(uintptr_t)&out.query;
    errno=0;
    out.rc=probe_ioctl(fd,DV_GET_INFO_REQUEST,&envelope);
    out.error=out.rc<0?errno:0;
    probe_close(fd);
    return out;
}

#ifndef DV_PROFILE_TEST
int main(int argc,char **argv) {
    (void)argv;
    if(argc!=1){fputs("No arguments accepted; fixed DV-info read only.\n",stderr);return 64;}
    alarm(5); /* A blocked kernel call may outlive this signal; not a hard timeout. */
    struct result out=inspect_profiles();
    alarm(0);
    printf("{\"opened\":%s,\"ioctl_rc\":%d,\"errno\":%d,"
        "\"supported_profiles\":%u,\"requested_profile\":%u,"
        "\"supported_level\":%u,\"reserved\":%u}\n",
        out.opened?"true":"false",out.rc,out.error,out.query.supported_profiles,
        out.query.requested_profile,out.query.supported_level,out.query.reserved);
    return out.opened && out.rc==0?0:1;
}
#endif
