package irispca;

/**
 * Iris veri seti modeli.
 *
 * @param ozellikler  sütun adları (sepal_length, sepal_width, petal_length, petal_width)
 * @param degerler    ölçümler, degerler[satır][sütun] (cm)
 * @param etiketler   her satırın türü (setosa, versicolor, virginica)
 * @param standart    true ise veri z-skor ile standartlaştırılmıştır
 */
public record VeriSeti(String[] ozellikler, double[][] degerler, String[] etiketler, boolean standart) {

    public int satirSayisi() {
        return degerler.length;
    }

    public int sutunSayisi() {
        return ozellikler.length;
    }

    /** Eksik (NaN) hücre sayısı. */
    public int eksikHucreSayisi() {
        int sayac = 0;
        for (double[] satir : degerler) {
            for (double x : satir) {
                if (Double.isNaN(x)) sayac++;
            }
        }
        return sayac;
    }

    @Override
    public String toString() {
        return "VeriSeti[" + satirSayisi() + "x" + sutunSayisi()
                + (standart ? ", standart" : ", ham") + ", eksik=" + eksikHucreSayisi() + "]";
    }
}
