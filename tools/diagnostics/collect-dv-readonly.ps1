param(
    [Parameter(Mandatory=$true)][string]$Serial,
    [string]$Adb='adb',
    [string]$OutputDirectory=(Join-Path $PWD ('dv-readonly-'+(Get-Date -Format 'yyyyMMdd-HHmmss')))
)
$ErrorActionPreference='Stop'
if(Test-Path -LiteralPath $OutputDirectory){throw 'Use a new report directory.'}
New-Item -ItemType Directory -Path $OutputDirectory | Out-Null
# No connect/pair, root, push/install, setprop, log clearing, service restart or settings write.
function Capture([string]$Name,[string[]]$Arguments) {
    $result=& $Adb -s $Serial @Arguments 2>&1
    $exit=$LASTEXITCODE
    $script:LastCaptureExit=$exit
    @('exit='+$exit)+@($result) | Set-Content -LiteralPath (Join-Path $OutputDirectory ($Name+'.txt')) -Encoding utf8
}
Capture 'state' @('get-state')
if($script:LastCaptureExit -ne 0){throw 'Device unavailable; remaining collection was not started.'}
$properties=@('ro.build.fingerprint','ro.vendor.build.fingerprint','ro.rjpj.machine.id','rjpj.machine.id',
    'ro.product.cpu.abilist','debug.stagefright.ccodec','ro.media.xml_variant.codecs',
    'ro.media.xml_variant.codecs_performance','ro.vendor.mtk_tv')
foreach($property in $properties){Capture ('prop-'+$property) @('shell','getprop',$property)}
Capture 'hidl-services' @('shell','lshal')
Capture 'c2-hal-native-dump' @('shell','lshal','debug','android.hardware.media.c2@1.1::IComponentStore/default')
Capture 'media-player' @('shell','dumpsys','media.player')
Capture 'media-codec' @('shell','dumpsys','media.codec')
Capture 'settings-package' @('shell','dumpsys','package','com.android.tv.settings')
Capture 'native-hashes' @('shell','sha256sum','/vendor/lib/libcodec2.MTK.so',
    '/vendor/lib/libcodec2store.so','/vendor/lib/libcom_mediatek_twoworlds_tv_jni.so',
    '/system_ext/priv-app/TvServices/TvServices.apk','/vendor/etc/media_codecs.xml',
    '/vendor/etc/media_codecs_performance.xml')
Capture 'codec-config-logs' @('logcat','-d','-v','threadtime','-s',
    'C2MtkComponentStore:*','Codec2Plugin:*','Codec2InfoBuilder:*','Codec2Client:*',
    'MediaCodecsXmlParser:*','MSTAR_VDEC_API_C2MIX:*','OMX_WRAPPER_MI3_C2MIX:*',
    'TV_MtkTvConfig:*','TVNative:*','MTKAPI:*','TvSettingsPlusMOD:*')
Write-Output ('Report saved: '+(Resolve-Path -LiteralPath $OutputDirectory).Path)
