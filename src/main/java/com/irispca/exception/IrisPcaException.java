package com.irispca.exception;

/**
 * Projedeki tüm alan (domain) hatalarının taban sınıfı.
 *
 * <pre>
 * IrisPcaException
 * ├── DataLoadException         veri okunamadı / bulunamadı
 * ├── DataValidationException   veri veya parametre doğrulaması başarısız
 * ├── PcaException              PCA hesaplaması sırasında hata
 * ├── VisualizationException    grafik üretimi sırasında hata
 * └── PipelineException         diğer tüm beklenmedik hatalar (sarmalanmış)
 * </pre>
 *
 * Hatalar {@link RuntimeException}'dan türetilmiştir (unchecked). Böylece
 * dinamik proxy üzerinden geçerken {@code UndeclaredThrowableException}'a
 * dönüşmezler ve iş sınıflarının imzalarını {@code throws} ile kirletmezler.
 */
public class IrisPcaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private String method;
    /** Hata yönetimi aspect'i bu hatayı daha önce kaydettiyse true (çift kaydı önler). */
    private boolean recorded;

    public IrisPcaException(String message) {
        super(message);
    }

    public IrisPcaException(String message, Throwable cause) {
        super(message, cause);
    }

    public IrisPcaException(String message, String method, Throwable cause) {
        super(message, cause);
        this.method = method;
    }

    public String getMethod() {
        return method;
    }

    /** Hatanın oluştuğu metod henüz bilinmiyorsa atar (ilk yakalayan aspect doldurur). */
    public void setMethodIfAbsent(String method) {
        if (this.method == null) {
            this.method = method;
        }
    }

    public boolean isRecorded() {
        return recorded;
    }

    public void markRecorded() {
        this.recorded = true;
    }

    /** Ham mesaj (metod öneki olmadan). */
    public String getRawMessage() {
        return super.getMessage();
    }

    @Override
    public String getMessage() {
        return method == null ? super.getMessage() : "[" + method + "] " + super.getMessage();
    }
}
