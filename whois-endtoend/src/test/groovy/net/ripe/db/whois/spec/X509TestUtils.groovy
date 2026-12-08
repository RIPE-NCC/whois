package net.ripe.db.whois.spec

import org.bouncycastle.asn1.cms.AttributeTable;
import org.bouncycastle.asn1.cms.CMSAttributes;
import org.bouncycastle.asn1.cms.Time;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cms.CMSAttributeTableGenerator;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.DefaultSignedAttributeTableGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.stream.Collectors;

/**
 * Helpers for building X509 (S/MIME) signed mail messages in integration tests.
 */
final class X509TestUtils {

    private static final String SIGNATURE_ALGORITHM = "SHA256withRSA";
    private static final byte[] LINE_SEPARATOR = "\n".getBytes(StandardCharsets.US_ASCII);

    private static final String DEFAULT_SUBJECT_DN = "C=NL,O=RIPE NCC,OU=DB,CN=Test User";
    private static final String DEFAULT_FROM = "Test User <test@ripe.net>";
    private static final String DEFAULT_SUBJECT = "NEW";
    private static final String DEFAULT_DATE = "Thu, 3 Jan 2013 09:34:00 +0100";

    static KeyPair createKeyPair() {
        try {
            final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Unable to create key pair", e);
        }
    }

    static X509Certificate createX509Certificate(final KeyPair keyPair) {
        return createX509Certificate(keyPair, DEFAULT_SUBJECT_DN);
    }

    // Self-signed X509 certificate for the given key pair, valid 2012-2032
    static X509Certificate createX509Certificate(final KeyPair keyPair, final String subjectDn) {
        try {
            final X500Name subject = new X500Name(subjectDn);
            final Date notBefore = Date.from(LocalDateTime.parse("2012-01-01T00:00:00").toInstant(ZoneOffset.UTC));
            final Date notAfter = Date.from(LocalDateTime.parse("2032-01-01T00:00:00").toInstant(ZoneOffset.UTC));

            final X509CertificateHolder holder = new JcaX509v3CertificateBuilder(
                    subject, BigInteger.valueOf(System.currentTimeMillis()), notBefore, notAfter, subject, keyPair.getPublic())
                    .build(new JcaContentSignerBuilder(SIGNATURE_ALGORITHM).build(keyPair.getPrivate()));

            return new JcaX509CertificateConverter().getCertificate(holder);
        } catch (OperatorCreationException | CertificateException e) {
            throw new IllegalStateException("Unable to create X509 certificate", e);
        }
    }

    // Certificate as RPSL "certif:" attribute lines
    static String toCertifAttributes(final X509Certificate certificate) {
        try {
            final String base64 = Base64.getMimeEncoder(64, LINE_SEPARATOR).encodeToString(certificate.getEncoded());
            final String pem = "-----BEGIN CERTIFICATE-----\n" + base64 + "\n-----END CERTIFICATE-----";

            return pem.lines()
                    .map(line -> "certif:         " + line + "\n")
                    .collect(Collectors.joining());
        } catch (CertificateException e) {
            throw new IllegalStateException("Unable to encode X509 certificate", e);
        }
    }

    // ---------- S/MIME message ----------

    // MIME body part (headers + content) that gets signed
    static String plainTextPart(final String content) {
        return "Content-Transfer-Encoding: 7bit\n" +
                "Content-Type: text/plain;\n" +
                "\tcharset=us-ascii\n" +
                "\n" +
                content +
                "\n";
    }

    static String sign(final String signedPart, final KeyPair keyPair, final X509Certificate certificate) {
        return sign(signedPart, keyPair, certificate, null);
    }

    // Detached PKCS#7 signature (base64) over the CRLF-canonicalised part.
    // signingTime == null leaves the signingTime attribute out.
    static String sign(final String signedPart, final KeyPair keyPair, final X509Certificate certificate, final Date signingTime) {
        try {
            final CMSAttributeTableGenerator signedAttributes = parameters -> {
                final AttributeTable attributes = new DefaultSignedAttributeTableGenerator()
                        .getAttributes(parameters)
                        .remove(CMSAttributes.signingTime);
                return signingTime == null ? attributes : attributes.add(CMSAttributes.signingTime, new Time(signingTime));
            };

            final CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
            generator.addSignerInfoGenerator(
                    new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                            .setSignedAttributeGenerator(signedAttributes)
                            .build(new JcaContentSignerBuilder(SIGNATURE_ALGORITHM).build(keyPair.getPrivate()), certificate));
            generator.addCertificates(new JcaCertStore(List.of(certificate)));

            final byte[] content = signedPart.replaceAll("\r?\n", "\r\n").getBytes(StandardCharsets.US_ASCII);
            final byte[] signature = generator.generate(new CMSProcessableByteArray(content), false).getEncoded();

            return Base64.getMimeEncoder(76, LINE_SEPARATOR).encodeToString(signature);
        } catch (OperatorCreationException | CertificateException | CMSException | IOException e) {
            throw new IllegalStateException("Unable to sign message", e);
        }
    }

    static String signedMultipartMessage(final String signedPart, final String signature) {
        return signedMultipartMessage(signedPart, signature, DEFAULT_FROM, DEFAULT_SUBJECT, DEFAULT_DATE);
    }

    // Full multipart/signed mail: signed part + smime.p7s signature part
    static String signedMultipartMessage(final String signedPart, final String signature,
                                         final String from, final String subject, final String date) {
        final String boundary = "Boundary_" + UUID.randomUUID();

        return "From: " + from + "\n" +
                "To: " + from + "\n" +
                "Subject: " + subject + "\n" +
                "Date: " + date + "\n" +
                "Message-Id: <" + UUID.randomUUID() + "@ripe.net>\n" +
                "Mime-Version: 1.0\n" +
                "Content-Type: multipart/signed;\n" +
                "\tboundary=\"" + boundary + "\";\n" +
                "\tprotocol=\"application/pkcs7-signature\";\n" +
                "\tmicalg=sha-256\n" +
                "\n" +
                "--" + boundary + "\n" +
                signedPart +
                "\n" +
                "--" + boundary + "\n" +
                "Content-Disposition: attachment;\n" +
                "\tfilename=smime.p7s\n" +
                "Content-Type: application/pkcs7-signature;\n" +
                "\tname=smime.p7s\n" +
                "Content-Transfer-Encoding: base64\n" +
                "\n" +
                signature + "\n" +
                "\n" +
                "--" + boundary + "--";
    }
}