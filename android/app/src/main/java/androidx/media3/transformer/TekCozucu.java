package androidx.media3.transformer;

/**
 * 5.69: Media3 1.8.1 CompositionPlayer, siradaki klibin cozucusunu onceden acar (varsayilan). 8K videoda telefonun donanimi
 * bu fazladan cozucuyu acamiyor ve onizleme cokuyor. Ayar bu surumde paket icine acik oldugu icin koprusu burada durur.
 */
public final class TekCozucu {
  private TekCozucu() {}

  /** Klipler tek cozucuyle sirayla cozulur. */
  public static CompositionPlayer.Builder uygula(CompositionPlayer.Builder b) {
    return b.setVideoPrewarmingEnabled(false);
  }
}
