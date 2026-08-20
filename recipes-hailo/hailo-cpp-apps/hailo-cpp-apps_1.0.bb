SUMMARY = "Hailo C++ standalone inference applications for Hailo-8 / Astrial (IMX8MP)"
DESCRIPTION = "Collection of standalone C++ inference apps using the HailoRT API."
HOMEPAGE = "https://github.com/hailocs/hailo-apps-internal"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://LICENSE;md5=ec44867c99de13393426600248d2bedd"

SRC_URI = "git://github.com/hailocs/hailo-apps-internal.git;protocol=https;branch=dev;submodules=1"
SRC_URI += "file://fix-cmake-xtensor.py"
SRC_URI += "file://0001-resources_manager-add-HailoRT-4.24.0-to-hailo8-comp.patch"
SRC_URI += "https://hailo-csdata.s3.eu-west-2.amazonaws.com/resources/onnxs/yolov8m-seg_post.onnx;name=onnx_postprocess;subdir=onnxs"
SRC_URI[onnx_postprocess.sha256sum] = "f3db663c64cfd43444cbaab64e2da94fa32dcca3514d45412a00ad8c8dfd4abd"

SRCREV = "${AUTOREV}"
PV = "1.0+git${SRCPV}"

S = "${UNPACKDIR}/git"

DEPENDS = " \
    cmake-native \
    libhailort \
    opencv \
    yaml-cpp \
    curl \
    xtl \
    xtensor \
    zlib \
    onnxruntime \
"

RDEPENDS:${PN} = " \
    libhailort \
    opencv \
    yaml-cpp \
    curl \
    onnxruntime \
    gstreamer1.0-plugins-base \
    gstreamer1.0-plugins-good \
    gstreamer1.0-plugins-bad \
"

HAILO_APPS = " \
    object_detection \
    instance_segmentation \
    classification \
    semantic_segmentation \
    pose_estimation \
    oriented_object_detection \
    depth_estimation_mono \
    depth_estimation_stereo \
    onnxrt_hailo_pipeline \
"

inherit pkgconfig cmake

EXTRA_OECMAKE += "-DONNXRUNTIME_DIR=${STAGING_DIR_TARGET}/usr"

do_configure:prepend() {
    python3 ${UNPACKDIR}/fix-cmake-xtensor.py ${S}
}

do_configure() {
    for app in ${HAILO_APPS}; do
        bbnote "Configuring ${app}"
        cmake -S ${S}/hailo_apps/cpp/${app} \
              -B ${B}/${app} \
              -DCMAKE_BUILD_TYPE=Release \
              -DCMAKE_TOOLCHAIN_FILE=${WORKDIR}/toolchain.cmake \
              ${EXTRA_OECMAKE}
    done
}

do_compile() {
    for app in ${HAILO_APPS}; do
        bbnote "Building ${app}"
        cmake --build ${B}/${app} -- ${PARALLEL_MAKE}
    done
}

do_install() {
    for app in ${HAILO_APPS}; do
        case ${app} in
            classification)          bin=classifier ;;
            oriented_object_detection) bin=oriented_obj_det ;;
            depth_estimation_mono)   bin=mono_depth_estimation ;;
            depth_estimation_stereo) bin=stereo_depth_estimation ;;
            *)                       bin=${app} ;;
        esac
        install -d ${D}/root/hailo-apps/${app}
        install -m 0755 ${B}/${app}/${bin} ${D}/root/hailo-apps/${app}/
        if [ -d ${B}/${app}/config ]; then
            cp -r ${B}/${app}/config ${D}/root/hailo-apps/${app}/config
        fi
    done

    # depth_estimation_stereo: copy left/right sample images
    install -m 0644 ${S}/hailo_apps/cpp/depth_estimation_stereo/left.jpg \
        ${D}/root/hailo-apps/depth_estimation_stereo/
    install -m 0644 ${S}/hailo_apps/cpp/depth_estimation_stereo/right.jpg \
        ${D}/root/hailo-apps/depth_estimation_stereo/

    # onnxrt_hailo_pipeline: install pre-fetched ONNX postprocess model
    install -m 0644 ${UNPACKDIR}/onnxs/yolov8m-seg_post.onnx \
        ${D}/root/hailo-apps/onnxrt_hailo_pipeline/
}

FILES:${PN} = "/root/hailo-apps/*"
INSANE_SKIP:${PN} = "dev-so ldflags"
