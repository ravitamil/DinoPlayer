package com.brouken.player;

/** Immutable, pinned catalog: the app never accepts executable code or arbitrary model URLs. */
public final class CaptionPack {
    public static final long ALIGNED_DECODER_BYTES = 89854537;
    public static final String ALIGNED_DECODER_SHA256 = "09e547cbcfe69b9f8ca7e4df4ac9d5b20e08af923537b77efd5ce895764c25d5";
    public static final class Asset {
        public final String name, url, sha256;
        public final long bytes;
        Asset(String name, String url, long bytes, String sha256) {
            this.name = name; this.url = url; this.bytes = bytes; this.sha256 = sha256;
        }
    }

    private static final String BASE_URL = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-base/resolve/bb53ee204431c90d314c1cc08d28d23e5b7927cc/";
    public static final Asset VAD = new Asset("vad.onnx", "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
            643854, "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6");

    public static final CaptionPack MULTILINGUAL = new CaptionPack("whisper-base-multilingual-v1", "Whisper Base (multilingual)", "auto", "transcribe", false,
            new Asset("encoder.onnx", BASE_URL + "base-encoder.int8.onnx", 29120534, "0b8fb1304b6109976038efff5ace81720e00386f3ff6b54ee8c75291ca0a1e11"),
            new Asset("decoder.onnx", BASE_URL + "base-decoder.int8.onnx", 130672026, "9759d217388a01b3a4c7c15533201067b48ae819c4daafc8624e64b9409dc02d"),
            new Asset("tokens.txt", BASE_URL + "base-tokens.txt", 816730, "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"), VAD);

    // Compatibility references
    public static final CaptionPack ENGLISH = MULTILINGUAL;
    public static final CaptionPack HINDI = MULTILINGUAL;

    private static final String TINY_URL = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/65176e2deb88badc814a94058666cadccc29b61c/";
    private static final String SENSE_URL = "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/2365baeacb507f821a0c8120fcee3d484dba7a07/";
    private static final String X_URL = "https://huggingface.co/csukuangfj2/sherpa-onnx-x-asr-zipformer-transducer-zh-en-int8-2026-06-03/resolve/bbc3ebbf8f134848f804967f3a3b69f981308a85/";
    public static final CaptionPack TINY = new CaptionPack("whisper-tiny-v1","Whisper Tiny (multilingual)","auto","transcribe",false,
            new Asset("encoder.onnx",TINY_URL+"tiny-encoder.int8.onnx",12937772,"d24fb083ae3b1041fc24e97971d60e280c9342201fbb67b0ab428a8b4a51a434"),
            new Asset("decoder.onnx",TINY_URL+"tiny-decoder.int8.onnx",89855401,"d2fece8dd42771f1df975c6c0445770d0c292bf7547c2cae04a6c0cc57540925"),
            new Asset("tokens.txt",TINY_URL+"tiny-tokens.txt",816730,"b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"),VAD);
    public static final CaptionPack WHISTLE = new CaptionPack("cactus-whistle-v1","Cactus Whistle","auto","transcribe",false,
            new Asset("whistle.cact","https://huggingface.co/Cactus-Compute/whistle/resolve/88cb00eeb8928ddbcd410b491584f938ba030b07/whistle.cact",
                    16919407,"b6e02f048568ac5d01a2042556c658061e699acbc0aa2a1439f52f3d461dffeb"),VAD);
    public static final CaptionPack SENSE = new CaptionPack("sensevoice-small-v1","SenseVoice Small","auto","transcribe",false,
            new Asset("model.onnx",SENSE_URL+"model.int8.onnx",239233841,"c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51"),
            new Asset("tokens.txt",SENSE_URL+"tokens.txt",315894,"f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc"),VAD);
    public static final CaptionPack X_ASR = new CaptionPack("x-asr-zh-en-20260603","X-ASR Zipformer","auto","transcribe",false,
            new Asset("encoder.onnx",X_URL+"encoder-epoch-99-avg-1.int8.onnx",161744450,"2964d4afd257762931184b15fac04bcae79158b6b84fd9441fc33c8eb5a360ab"),
            new Asset("decoder.onnx",X_URL+"decoder-epoch-99-avg-1.onnx",11309084,"c6a045cd52d4d2693c19218f404be6e37b6130e1244814ce31fa2188e4355cb5"),
            new Asset("joiner.onnx",X_URL+"joiner-epoch-99-avg-1.int8.onnx",2581422,"82e88dad29301e29144565cd3b7347fa163f07ddb30ea60346b7c4c536adf4ba"),
            new Asset("tokens.txt",X_URL+"tokens.txt",59240,"ad0df596d9cc60c90795409549ccf7d1c4f901bdc060dd6b2b067d9ef2fddfaf"),VAD);

    public static final CaptionPack[] ALL = {MULTILINGUAL,TINY,WHISTLE,X_ASR,SENSE};

    boolean whisper() { return this == MULTILINGUAL || this == TINY; }
    String languages() {
        if (this == WHISTLE) return "English, German, French, Spanish, Italian, Dutch, Polish";
        if (this == SENSE) return "Mandarin, Cantonese, English, Japanese, Korean";
        if (this == X_ASR) return "Chinese and English (automatic)";
        return "Multilingual with English translation";
    }

    String effectiveLanguage(String requested) {
        if (requested == null || requested.isEmpty() || this == X_ASR) return "auto";
        if (whisper()) return requested;
        String supported = this == WHISTLE ? " en de fr es it nl pl " : " zh yue en ja ko ";
        return supported.contains(" " + requested + " ") ? requested : "auto";
    }
    public final String id, title, language, task;
    public final boolean aligned;
    public final Asset[] assets;

    private CaptionPack(String id, String title, String language, String task, boolean aligned, Asset... assets) {
        this.id = id; this.title = title; this.language = language; this.task = task;
        this.aligned = aligned; this.assets = assets;
    }

    public long downloadBytes() {
        long total = 0;
        for (Asset asset : assets) total += asset.bytes;
        return total;
    }

    public String cacheIdentity() {
        StringBuilder identity = new StringBuilder(id).append(':').append(language).append(':').append(task);
        if (aligned) identity.append(':').append(ALIGNED_DECODER_SHA256);
        for (Asset asset : assets) identity.append(':').append(asset.sha256);
        return identity.toString();
    }

    public static CaptionPack find(String id) {
        if (id == null) return MULTILINGUAL;
        for (CaptionPack pack : ALL) if (pack.id.equals(id)) return pack;
        if ("hindi-base-translate-v1".equals(id) || "english-tiny-aligned-v1".equals(id)) return MULTILINGUAL;
        return MULTILINGUAL;
    }
}
