// Keep memory bounded on the camera. Only single-scan, 8-bit color JPEGs are accepted.
#include <jni.h>
#include <stdio.h>
#include <setjmp.h>
#include <stdlib.h>
#include <string.h>
#include <jpeglib.h>
#include <zlib.h>

struct job {
    struct jpeg_error_mgr err;
    jmp_buf bail;
    struct jpeg_decompress_struct src;
    struct jpeg_compress_struct dst;
    FILE *in, *out;
    unsigned char *embedded, *encoded;
    unsigned long length, bytes;
    int thumb, film;
    struct jpeg_destination_mgr dest;
    uLong crc;
    JNIEnv *env;
    jobject progress;
    jfieldID percent;
    unsigned char read_buf[131072], write_buf[131072];
};

static void fail(j_common_ptr c) {
    longjmp(((struct job *)c->err)->bail, 1);
}

// Checksum the intended stream once, then verify the published file independently in Java.
static void begin_output(j_compress_ptr d) {
    struct job *j = d->client_data;
    j->dest.next_output_byte = j->write_buf;
    j->dest.free_in_buffer = sizeof(j->write_buf);
}

static void write_chunk(j_compress_ptr d, size_t n) {
    struct job *j = d->client_data;
    j->crc = crc32(j->crc, j->write_buf, (uInt)n);
    if (fwrite(j->write_buf, 1, n, j->out) != n) fail((j_common_ptr)d);
}

static boolean full_buffer(j_compress_ptr d) {
    struct job *j = d->client_data;
    write_chunk(d, sizeof(j->write_buf));
    begin_output(d);
    return TRUE;
}

static void end_output(j_compress_ptr d) {
    struct job *j = d->client_data;
    write_chunk(d, sizeof(j->write_buf) - j->dest.free_in_buffer);
}

static void message(j_common_ptr c, int level) {
    // In particular, reject the synthetic EOI that libjpeg supplies on short reads.
    if (level < 0) fail(c);
}

static unsigned word(const unsigned char *p, int little) {
    return little ? p[0] + 256u * p[1] : 256u * p[0] + p[1];
}

// Do not copy the old embedded preview, MakerNote offsets, or original dimensions.
static int orientation(jpeg_saved_marker_ptr m) {
    for (; m; m = m->next) {
        if (m->data_length < 16 || memcmp(m->data, "Exif\0\0", 6)) continue;
        const unsigned char *t = m->data + 6;
        unsigned size = m->data_length - 6;
        int le = t[0] == 'I';
        if (word(t + 2, le) != 42 || word(t + (le ? 6 : 4), le)) continue;
        unsigned offset = word(t + (le ? 4 : 6), le);
        if (offset > size - 2) continue;
        unsigned entries = word(t + offset, le);
        offset += 2;
        for (unsigned i = 0; i < entries && size - offset >= 12; i++, offset += 12) {
            const unsigned char *p = t + offset;
            if (word(p, le) == 274 && word(p + 2, le) == 3) {
                unsigned value = word(p + 8, le);
                if (value >= 1 && value <= 8) return (int)value;
            }
        }
    }
    return 1;
}

static int convert(struct job *j, unsigned a, unsigned b) {
    struct jpeg_decompress_struct *s = &j->src;
    struct jpeg_compress_struct *d = &j->dst;
    s->err = d->err = jpeg_std_error(&j->err);
    j->err.error_exit = fail;
    j->err.emit_message = message;
    if (setjmp(j->bail)) return 0;
    jpeg_create_decompress(s);
    if (j->embedded) jpeg_mem_src(s, j->embedded, j->length);
    else jpeg_stdio_src(s, j->in);
    jpeg_save_markers(s, JPEG_APP0 + 1, 65535);
    jpeg_read_header(s, TRUE);
    if (s->num_components != 3 || s->data_precision != 8 || s->jpeg_color_space != JCS_YCbCr ||
        s->image_width > 6000 || s->image_height > 4000 || (!j->embedded && s->image_width * 2 != s->image_height * 3) ||
        jpeg_has_multiple_scans(s) || s->arith_code || !a || !b || a > 7 || b > 7) return 0;

    unsigned unit = s->image_height / b;
    if (!unit || unit * a > s->image_width) return 0;
    unsigned width = unit * a, height = unit * b;
    unsigned x = (s->image_width - width) / 2, y = (s->image_height - height) / 2;
    if (j->embedded) {
        if (j->thumb) {
            if (s->image_width != 160 || s->image_height != 120) return 0;
            width = 84; height = 98; x = 38; y = 11;
        } else {
            if (s->image_width != 1616 || s->image_height != 1080) return 0;
            width = 900; height = 1050; x = 361; y = 15;
        }
    } else if (j->film && s->image_width == 6000) {
        // Same aperture as the 32-column-aligned ARW crop, minus the 12px sensor margin.
        width = 3360; height = 3920; x = 1332; y = 40;
    }
    s->out_color_space = JCS_YCbCr;
    jpeg_start_decompress(s);
    // Skip decoding the outer columns. libjpeg rounds the left edge to a block.
    JDIMENSION left = x, span = width;
    jpeg_crop_scanline(s, &left, &span);
    if (left > x || span < x - left + width) return 0;
    jpeg_create_compress(d);
    if (j->embedded) jpeg_mem_dest(d, &j->encoded, &j->bytes);
    else {
        d->client_data = j;
        d->dest = &j->dest;
        j->dest.init_destination = begin_output;
        j->dest.empty_output_buffer = full_buffer;
        j->dest.term_destination = end_output;
    }
    d->image_width = width;
    d->image_height = height;
    d->input_components = 3;
    d->in_color_space = JCS_YCbCr;
    jpeg_set_defaults(d);
    jpeg_set_quality(d, j->embedded ? 72 : 96, TRUE);
    if (!j->embedded) d->comp_info[0].v_samp_factor = 1;  // 4:2:2
    jpeg_start_compress(d, TRUE);
    JOCTET exif[] = {'E','x','i','f',0,0, 'I','I',42,0,8,0,0,0,1,0,
                      18,1,3,0,1,0,0,0,1,0,0,0,0,0,0,0};
    exif[24] = (JOCTET)orientation(s->marker_list);
    jpeg_write_marker(d, JPEG_APP0 + 1, exif, sizeof(exif));
    JSAMPARRAY line = (*s->mem->alloc_sarray)((j_common_ptr)s, JPOOL_IMAGE, 3 * span, 1);
    while (s->output_scanline < s->output_height) {
        unsigned row = s->output_scanline;
        if (!j->embedded && (row & 63) == 0)
            (*j->env)->SetIntField(j->env, j->progress, j->percent, (jint)(100 * row / s->output_height));
        if (jpeg_read_scanlines(s, line, 1) != 1) return 0;
        if (row >= y && row < y + height) {
            JSAMPROW start = line[0] + 3 * (x - left);
            if (jpeg_write_scanlines(d, &start, 1) != 1) return 0;
        }
    }
    if (!jpeg_finish_decompress(s)) return 0;
    jpeg_finish_compress(d);
    return j->embedded || (!ferror(j->in) && !ferror(j->out));
}

JNIEXPORT jlong JNICALL Java_dev_roll67_Crop_encode(
    JNIEnv *env, jclass klass, jstring src, jstring tmp, jint a, jint b, jboolean film, jobject progress) {
    (void)klass;
    jclass status = (*env)->GetObjectClass(env, progress);
    if (!status) return -1;
    jfieldID percent = (*env)->GetFieldID(env, status, "percent", "I");
    if (!percent) return -1;
    const char *in = (*env)->GetStringUTFChars(env, src, NULL);
    if (!in) return -1;
    const char *out = (*env)->GetStringUTFChars(env, tmp, NULL);
    struct job *j = out ? calloc(1, sizeof(*j)) : NULL;
    int ok = 0;
    jlong result = -1;
    if (j) {
        j->film = film;
        j->env = env;
        j->progress = progress;
        j->percent = percent;
        j->in = fopen(in, "rb");
        if (j->in) j->out = fopen(out, "wb");
        if (j->out) {
            setvbuf(j->in, (char *)j->read_buf, _IOFBF, sizeof(j->read_buf));
            setvbuf(j->out, NULL, _IONBF, 0);
            ok = convert(j, (unsigned)a, (unsigned)b);
            if (fclose(j->out)) ok = 0;
        }
        if (j->in) fclose(j->in);
        if (j->dst.mem) jpeg_destroy_compress(&j->dst);
        if (j->src.mem) jpeg_destroy_decompress(&j->src);
        if (ok) result = (jlong)j->crc;
        free(j);
    }
    if (out) (*env)->ReleaseStringUTFChars(env, tmp, out);
    (*env)->ReleaseStringUTFChars(env, src, in);
    return result;
}

// Replace the two embedded JPEGs without moving Sony's offset-addressed metadata.
// The sensor strip is handled separately and never enters a JPEG codec.
JNIEXPORT jint JNICALL Java_dev_roll67_Crop_preview(
    JNIEnv *env, jclass klass, jbyteArray header, jint offset, jint length, jboolean thumb) {
    (void)klass;
    if (length < 16 || offset < 0 || offset > (*env)->GetArrayLength(env, header) - length) return 0;
    struct job *j = calloc(1, sizeof(*j));
    if (!j) return 0;
    j->thumb = thumb;
    j->length = (unsigned long)length;
    j->embedded = malloc((size_t)length);
    int result = 0;
    if (j->embedded) {
        (*env)->GetByteArrayRegion(env, header, offset, length, (jbyte *)j->embedded);
        if (convert(j, 6, 7) && j->bytes <= j->length) {
            result = (int)j->bytes;
            (*env)->SetByteArrayRegion(env, header, offset, result, (jbyte *)j->encoded);
        }
        if (j->dst.mem) jpeg_destroy_compress(&j->dst);
        if (j->src.mem) jpeg_destroy_decompress(&j->src);
        free(j->embedded);
        free(j->encoded);
    }
    free(j);
    return result;
}

// The PlayMemories card service can reject fsync as an unsupported operation.
// Keep real media errors fatal. Java checks the closed file again in either case.
#include <errno.h>
#include <fcntl.h>
#include <unistd.h>

JNIEXPORT jboolean JNICALL Java_dev_roll67_Crop_flushFile(
    JNIEnv *env, jclass klass, jstring filename) {
    (void)klass;
    const char *path = (*env)->GetStringUTFChars(env, filename, NULL);
    if (!path) return JNI_FALSE;
    int fd = open(path, O_RDONLY);
    (*env)->ReleaseStringUTFChars(env, filename, path);
    if (fd < 0) return JNI_FALSE;
    int rc;
    do { rc = fsync(fd); } while (rc < 0 && errno == EINTR);
    int ok = rc == 0 || errno == EINVAL || errno == ENOSYS || errno == EOPNOTSUPP;
    return close(fd) == 0 && ok ? JNI_TRUE : JNI_FALSE;
}
