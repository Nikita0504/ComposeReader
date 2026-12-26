#!/usr/bin/env bash
set -euo pipefail

sdk_root="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Android SDK location is missing}}"
sdkmanager="$sdk_root/cmdline-tools/latest/bin/sdkmanager"

if [[ ! -x "$sdkmanager" ]]; then
    tools_dir=$(mktemp -d)
    trap 'rm -rf -- "$tools_dir"' EXIT
    curl -fsSL --retry 3 https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip \
        -o "$tools_dir/tools.zip"
    echo "7ec965280a073311c339e571cd5de778b9975026cfbe79f2b1dcb1e15317ee  $tools_dir/tools.zip" | sha256sum --check
    unzip -q "$tools_dir/tools.zip" -d "$tools_dir"
    sdkmanager="$tools_dir/cmdline-tools/bin/sdkmanager"
fi

# sdkmanager can exit before it reads all answers from yes.
(set +o pipefail; yes | "$sdkmanager" --sdk_root="$sdk_root" --licenses > /dev/null)
"$sdkmanager" --sdk_root="$sdk_root" --install "platforms;android-37.0" "build-tools;36.0.0"
