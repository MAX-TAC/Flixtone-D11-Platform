[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$SourceSuper,
    [Parameter(Mandatory)][string]$ErofsTools,
    [Parameter(Mandatory)][string]$WorkRoot,
    [string]$PythonPath,
    [ValidateSet('system_a','vendor_a','product_a','system_ext_a')]
    [string[]]$Partitions=@('system_a','vendor_a','product_a','system_ext_a')
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..\..')).Path
$baseline = Get-Content -LiteralPath (Join-Path $repoRoot 'firmware\v1\baseline-manifest.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$pin = Get-Content -LiteralPath (Join-Path $repoRoot 'firmware\v1\erofs-toolchain.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$source = (Resolve-Path -LiteralPath $SourceSuper).Path
$tools = (Resolve-Path -LiteralPath $ErofsTools).Path
$work = [System.IO.Path]::GetFullPath($WorkRoot)
if (Test-Path -LiteralPath $work) { throw 'WorkRoot must be a new directory; existing outputs are never overwritten.' }
if (-not (Get-Item -LiteralPath $source).PSIsContainer -and $source -notmatch '^\\\\[.?]\\') {
    $superBaseline = @($baseline.images | Where-Object { $_.file -eq 'FlixTone_8054_Backup/super.img' })[0]
} else { throw 'SourceSuper must be an ordinary image file.' }
if ((Get-Item -LiteralPath $source).Length -ne $superBaseline.bytes) { throw 'Source size mismatch.' }
if (-not $PythonPath) {
    $runtimePython = [Environment]::GetEnvironmentVariable('CODEX_PRIMARY_RUNTIME_PYTHON')
    if ($runtimePython -and (Test-Path -LiteralPath $runtimePython)) { $PythonPath = $runtimePython }
}
if (-not $PythonPath) {
    $node = Get-Command node.exe -ErrorAction SilentlyContinue
    if ($node) {
        $deps = Split-Path (Split-Path (Split-Path $node.Source -Parent) -Parent) -Parent
        $candidate = Join-Path $deps 'python\python.exe'
        if (Test-Path -LiteralPath $candidate) { $PythonPath = $candidate }
    }
}
if (-not $PythonPath) { throw 'Pass an accessible Python 3 interpreter through -PythonPath.' }
$PythonPath = (Resolve-Path -LiteralPath $PythonPath).Path
foreach ($file in $pin.files) {
    $path = Join-Path $tools $file.file
    if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $file.sha256) {
        throw ('Unreviewed EROFS binary: ' + $file.file)
    }
}
$drive = [System.IO.DriveInfo]::new([System.IO.Path]::GetPathRoot($work))
if ($drive.AvailableFreeSpace -lt (6 * $superBaseline.bytes + 2GB)) { throw 'Insufficient free space for the complete control run.' }
New-Item -ItemType Directory -Path $work -ErrorAction Stop | Out-Null
$bin = Join-Path $work 'erofs-runtime\bin'
$etc = Join-Path $work 'erofs-runtime\etc'
New-Item -ItemType Directory -Path $bin,$etc | Out-Null
foreach ($file in $pin.files) { Copy-Item -LiteralPath (Join-Path $tools $file.file) -Destination (Join-Path $bin $file.file) }
# Private Cygwin runtime only. Native Windows ACLs are unchanged. Linux metadata
# is carried by the image/PAX, never inferred from host permissions.
$mountPath = $work.Replace('\','/').Replace(' ','\040').Replace("`t",'\011')
[System.IO.File]::WriteAllText((Join-Path $etc 'fstab'),($mountPath+' /work ntfs binary,noacl 0 0'+[char]10),[System.Text.UTF8Encoding]::new($false))
$script:toolRuns = @()
function Invoke-ControlTool {
    param([string]$Name,[string]$Executable,[string[]]$ToolArguments)
    $output = & $Executable @ToolArguments 2>&1 | Out-String
    $code = $LASTEXITCODE
    $output = $output.Replace([string][char]0,'')
    [System.IO.File]::WriteAllText((Join-Path $work ($Name+'.log')),$output,[System.Text.UTF8Encoding]::new($false))
    $script:toolRuns += [ordered]@{ step=$Name; exit_code=$code }
    if ($code -ne 0) { throw ($Name+' failed; inspect '+$Name+'.log') }
    Write-Output ($Name+': PASS')
}
try {
    $lpScript = Join-Path $PSScriptRoot 'lp_image.py'
    $erofsScript = Join-Path $PSScriptRoot 'erofs_tar.py'
    $logical = Join-Path $work 'stock-logical'
    Invoke-ControlTool 'lp-inspect' $PythonPath @($lpScript,'inspect',$source,'--expected-sha256',$superBaseline.sha256,'--report',(Join-Path $work 'stock-lp-inspection.json'))
    Invoke-ControlTool 'lp-extract' $PythonPath @($lpScript,'extract',$source,'--expected-sha256',$superBaseline.sha256,'--outdir',$logical)
    Invoke-ControlTool 'lp-reassemble' $PythonPath @($lpScript,'control-reassemble',$source,'--expected-sha256',$superBaseline.sha256,'--images-dir',$logical,'--output',(Join-Path $work 'CONTROL-IDENTICAL-NOT-FOR-FLASHING.img'),'--report',(Join-Path $work 'lp-control-reassembly.json'))
    foreach ($name in @('system_a','vendor_a','product_a','system_ext_a')) {
        Invoke-ControlTool ($name+'-fsck') (Join-Path $bin 'fsck.erofs.exe') @('--extract',('/work/stock-logical/'+$name+'.img'))
    }
    $partitionResults = @()
    foreach ($partition in ($Partitions | Select-Object -Unique)) {
        $plainName=$partition+'-plain'
        $plain=Join-Path $work $plainName
        New-Item -ItemType Directory -Path $plain | Out-Null
        Invoke-ControlTool ($partition+'-decode') (Join-Path $bin 'fsck.erofs.exe') @(('--extract=/work/'+$plainName),'--no-preserve',('/work/stock-logical/'+$partition+'.img'))
        $originalInventory=Join-Path $work ($partition+'-original-inventory.json')
        $tarName=$partition+'-metadata.pax.tar'
        Invoke-ControlTool ($partition+'-export-pax') $PythonPath @($erofsScript,(Join-Path $logical ($partition+'.img')),'--dump',(Join-Path $bin 'dump.erofs.exe'),'--workroot',$work,'--data-root',$plain,'--tar',(Join-Path $work $tarName),'--report',$originalInventory)
        $original=Get-Content -LiteralPath $originalInventory -Raw -Encoding UTF8 | ConvertFrom-Json
        $mkfsArguments=@('--quiet','--tar=f','-z','lz4hc','--mkfs-time','--preserve-mtime',('-T'+$original.build_time),('-U'+$original.uuid),'-Eforce-inode-extended')
        $rebuiltNames=@(($partition+'-control-NOT-FOR-FLASHING.img'),($partition+'-repro-NOT-FOR-FLASHING.img'))
        for($i=0;$i -lt $rebuiltNames.Count;$i++) {
            Invoke-ControlTool ($partition+'-mkfs-'+$i) (Join-Path $bin 'mkfs.erofs.exe') ($mkfsArguments+@(('/work/'+$rebuiltNames[$i]),('/work/'+$tarName)))
        }
        $first=(Get-FileHash -LiteralPath (Join-Path $work $rebuiltNames[0]) -Algorithm SHA256).Hash.ToLowerInvariant()
        $second=(Get-FileHash -LiteralPath (Join-Path $work $rebuiltNames[1]) -Algorithm SHA256).Hash.ToLowerInvariant()
        if($first -ne $second){throw ('Repeated EROFS builds differ: '+$partition)}
        $decodedName=$partition+'-rebuilt-plain'
        $decoded=Join-Path $work $decodedName
        New-Item -ItemType Directory -Path $decoded | Out-Null
        Invoke-ControlTool ($partition+'-rebuilt-decode') (Join-Path $bin 'fsck.erofs.exe') @(('--extract=/work/'+$decodedName),'--no-preserve',('/work/'+$rebuiltNames[0]))
        $comparisonPath=Join-Path $work ($partition+'-rebuilt-inventory.json')
        Invoke-ControlTool ($partition+'-compare') $PythonPath @($erofsScript,(Join-Path $work $rebuiltNames[0]),'--dump',(Join-Path $bin 'dump.erofs.exe'),'--workroot',$work,'--data-root',$decoded,'--report',$comparisonPath,'--compare',$originalInventory)
        $comparison=Get-Content -LiteralPath $comparisonPath -Raw -Encoding UTF8 | ConvertFrom-Json
        if(-not $comparison.comparison.semantic_match){throw ('EROFS metadata/content mismatch: '+$partition)}
        $partitionResults+=[ordered]@{partition=$partition;compared_entries=$original.entries.Count;semantic_differences=0;semantic_match=$true;repeated_build_byte_identical=$true;rebuilt_filesystem_sha256=$first;rebuilt_filesystem_bytes=(Get-Item -LiteralPath (Join-Path $work $rebuiltNames[0])).Length;incompatible_feature_bits=$comparison.incompat}
    }
    $finalSource = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($finalSource -ne $superBaseline.sha256) { throw 'Original image changed during the run.' }
    $lp = Get-Content -LiteralPath (Join-Path $work 'stock-lp-inspection.json') -Raw -Encoding UTF8 | ConvertFrom-Json
    $summary = [ordered]@{
        schema_version=1; status='CONTROL_STAGE_PASS_NOT_FLASHABLE'; target_machine_id='8054';
        base_version=$baseline.base_version; source_super_sha256=$finalSource;
        lp_metadata_copies=$lp.metadata_copies; lp_control_reassembly_byte_identical=$true;
        original_erofs_partitions_checked=@('system_a','vendor_a','product_a','system_ext_a');
        rebuilt_partitions=@($partitionResults.partition); partition_results=$partitionResults;
        compared_entries=($partitionResults.compared_entries | Measure-Object -Sum).Sum;
        semantic_metadata_and_content_match=$true; semantic_differences=0;
        repeated_erofs_build_byte_identical=$true;
        original_images_modified=$false; avb_changed=$false; flashable_claimed=$false;
        device_access_performed=$false; steps=$script:toolRuns;
        pending=@('final APK selection and changes','AVB signing/hashtree integration','hardware acceptance','recovery validation');
        erofs_partitions_not_rebuilt=@(@('system_a','vendor_a','product_a','system_ext_a') | Where-Object {$_ -notin $partitionResults.partition})
    }
    [System.IO.File]::WriteAllText((Join-Path $work 'control-summary.json'),(($summary|ConvertTo-Json -Depth 9)+[Environment]::NewLine),[System.Text.UTF8Encoding]::new($false))
    Write-Output 'CONTROL_STAGE_PASS_NOT_FLASHABLE'
} catch {
    $failure=[ordered]@{status='FAILED_NOT_FLASHABLE';error=$_.Exception.Message;steps=$script:toolRuns;device_access_performed=$false}
    [System.IO.File]::WriteAllText((Join-Path $work 'control-failure.json'),($failure|ConvertTo-Json -Depth 6),[System.Text.UTF8Encoding]::new($false))
    throw
}
