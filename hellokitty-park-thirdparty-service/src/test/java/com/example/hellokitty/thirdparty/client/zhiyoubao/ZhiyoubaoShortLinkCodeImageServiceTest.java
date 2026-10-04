package com.example.hellokitty.thirdparty.client.zhiyoubao;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.config.zhiyoubao.ZhiyoubaoApiProperties;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoCodeImageItem;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoCodeImagesResponse;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ZhiyoubaoShortLinkCodeImageServiceTest {

    private static final String ORDER_CODE = "HKP-QR-ORDER-001";
    private static final String PAGE_URL = "https://boss.zhiyoubao.com/boss/gmCheckNo.htm?HKP-PAGE-001";
    private static final String IMAGE_URL = "https://boss.zhiyoubao.com/boss/gmCheckCode.htm?HKP-QR-TOKEN";
    private static final String SHORT_URL = "https://t.zhiyoubao.com/s/HKP-QR-001";

    @Test
    void parseScenicButtonsShouldExtractAllEntries() {
        String html = """
                <input type="hidden" id="numHidden" value="3">
                <div id="divHead">
                <div class="swiper-slide btn-scenic" data-id="HKP-DETAIL-001"
                             data-gmcode="HKP-GM-CODE">2026年暑期套票二日成人票<p>凯蒂猫家园</p>
                        </div>
                <div class="swiper-slide btn-scenic" data-id="HKP-DETAIL-002"
                             data-gmcode="HKP-GM-CODE">2026年暑期套票二日儿童票<p>凯蒂猫家园</p>
                        </div>
                <div class="swiper-slide btn-scenic" data-id="HKP-DETAIL-003"
                             data-gmcode="HKP-GM-CODE">2026年暑期套票二日成人票A<p>凯蒂猫家园</p>
                        </div>
                </div>
                """;

        List<ZhiyoubaoShortLinkCodeImageService.ScenicButton> buttons =
                ZhiyoubaoShortLinkCodeImageService.parseScenicButtons(html);

        assertThat(buttons).hasSize(3);
        assertThat(buttons.get(0).orderDetailId()).isEqualTo("HKP-DETAIL-001");
        assertThat(buttons.get(0).title()).contains("成人票");
        assertThat(buttons.get(1).title()).contains("儿童票");
        assertThat(buttons.get(2).title()).contains("成人票A");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<img id=\"img\" src=\"gmCheckCode.htm?HKP-QR-TOKEN\" style=\"width:100%\">",
            "<IMG SRC='gmCheckCode.htm?HKP-QR-TOKEN' style='width:100%' ID='img' />",
            "<img src=/boss/gmCheckCode.htm?HKP-QR-TOKEN id=img>",
            "<img src='https://boss.zhiyoubao.com:443/boss/gmCheckCode.htm?HKP-QR-TOKEN' id='img'>"
    })
    void parseSingleCodeImageShouldAcceptVendorRelativeUrlAndAttributeVariants(String html) {
        URI result = ZhiyoubaoShortLinkCodeImageService.parseSingleCodeImageUri(html, PAGE_URL);

        assertThat(result).isNotNull();
        assertThat(result.getPath()).isEqualTo("/boss/gmCheckCode.htm");
        assertThat(result.getRawQuery()).isEqualTo("HKP-QR-TOKEN");
    }

    @Test
    void parseSingleCodeImageShouldDecodeHtmlEntitiesWithoutDecodingCredential() {
        URI result = ZhiyoubaoShortLinkCodeImageService.parseSingleCodeImageUri(
                "<img src='gmCheckCode.htm?HKP-TOKEN=a%2Bb%3D&amp;v=1' id='img'>", PAGE_URL);

        assertThat(result).isEqualTo(URI.create(
                "https://boss.zhiyoubao.com/boss/gmCheckCode.htm?HKP-TOKEN=a%2Bb%3D&v=1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<img id='logo' src='gmCheckCode.htm?HKP-QR-TOKEN'>",
            "<img id='img' src='logo.png?HKP-QR-TOKEN'>",
            "<img id='img' src='https://example.invalid/boss/gmCheckCode.htm?HKP-QR-TOKEN'>",
            "<img id='img' src='//other.zhiyoubao.com/boss/gmCheckCode.htm?HKP-QR-TOKEN'>",
            "<img id='img' src='http://boss.zhiyoubao.com/boss/gmCheckCode.htm?HKP-QR-TOKEN'>",
            "<img id='img' src='https://boss.zhiyoubao.com:8443/boss/gmCheckCode.htm?HKP-QR-TOKEN'>",
            "<img id='img' src='https://HKP-USER@boss.zhiyoubao.com/boss/gmCheckCode.htm?HKP-QR-TOKEN'>",
            "<img id='img' src='data:image/png;base64,HKP-QR-TOKEN'>",
            "<img id='img' src='gmCheckCode.htm'>",
            "<img id='img' src='gmCheckCode.htm?HKP-QR-TOKEN#HKP-FRAGMENT'>"
    })
    void parseSingleCodeImageShouldRejectNonCodeOrExternalImages(String html) {
        assertThat(ZhiyoubaoShortLinkCodeImageService.parseSingleCodeImageUri(html, PAGE_URL)).isNull();
    }

    @Test
    void parseSingleCodeImageShouldRejectUntrustedPageHost() {
        assertThat(ZhiyoubaoShortLinkCodeImageService.parseSingleCodeImageUri(
                "<img id='img' src='gmCheckCode.htm?HKP-QR-TOKEN'>",
                "https://zhiyoubao.com.example.invalid/boss/gmCheckNo.htm?HKP-PAGE")).isNull();
    }

    @Test
    void querySingleCodeShouldAcceptJpegEvenWhenVendorLabelsItGif() throws Exception {
        Fixture fixture = fixture();
        byte[] jpeg = imageBytes("jpeg");
        expectSinglePage(fixture);
        fixture.imageServer.expect(requestTo(IMAGE_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Referer", PAGE_URL))
                .andRespond(withSuccess(jpeg, new MediaType("image", "gif", StandardCharsets.UTF_8)));

        ZhiyoubaoCodeImagesResponse response = fixture.service.queryCodeImages(ORDER_CODE);

        assertThat(response.orderCode()).isEqualTo(ORDER_CODE);
        assertThat(response.shortUrl()).isEqualTo(SHORT_URL);
        assertThat(response.pageUrl()).isEqualTo(PAGE_URL);
        assertThat(response.items()).hasSize(1);
        ZhiyoubaoCodeImageItem item = response.items().get(0);
        assertThat(Base64.getDecoder().decode(item.codeImage())).isEqualTo(jpeg);
        assertThat(List.of(item.title(), item.orderDetailId(), item.orderAuthId(), item.assistCheckNo(),
                item.checkStatus(), item.checkStatusStr())).containsOnly("");
        ArgumentCaptor<ThirdPartyApiCallLogRecord> logs = ArgumentCaptor.forClass(ThirdPartyApiCallLogRecord.class);
        verify(fixture.logs).save(logs.capture());
        assertThat(logs.getValue().callStatus()).isEqualTo("SUCCESS");
        assertThat(logs.getValue().responsePayload().get("itemCount")).isEqualTo(1);
        assertThat(logs.getValue().responsePayload().toString()).doesNotContain(item.codeImage());
        fixture.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "gif"})
    void querySingleCodeShouldAcceptOtherImageFormats(String format) throws Exception {
        Fixture fixture = fixture();
        byte[] image = imageBytes(format);
        expectSinglePage(fixture);
        fixture.imageServer.expect(requestTo(IMAGE_URL)).andRespond(withSuccess(image, MediaType.APPLICATION_OCTET_STREAM));

        assertThat(Base64.getDecoder().decode(fixture.service.queryCodeImages(ORDER_CODE).items().get(0).codeImage()))
                .isEqualTo(image);
        fixture.verify();
    }

    @Test
    void querySingleCodeShouldRejectHtmlResponse() {
        Fixture fixture = fixture();
        expectSinglePage(fixture);
        fixture.imageServer.expect(requestTo(IMAGE_URL)).andRespond(withSuccess(
                "<html><body>HKP vendor image request failed</body></html>", MediaType.TEXT_HTML));

        assertImageEmpty(fixture);
        fixture.verify();
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 404, 500})
    void querySingleCodeShouldRejectRedirectsAndFailedImageResponses(int status) throws Exception {
        Fixture fixture = fixture();
        expectSinglePage(fixture);
        fixture.imageServer.expect(requestTo(IMAGE_URL)).andRespond(withStatus(HttpStatus.valueOf(status))
                .header("Location", "https://example.invalid/HKP-QR-REDIRECT")
                .body(imageBytes("jpeg")));

        assertImageEmpty(fixture);
        fixture.verify();
    }

    @Test
    void querySingleCodeShouldRejectOversizedImage() {
        Fixture fixture = fixture();
        expectSinglePage(fixture);
        byte[] oversized = new byte[2 * 1024 * 1024 + 1];
        oversized[0] = (byte) 0xff;
        oversized[1] = (byte) 0xd8;
        oversized[2] = (byte) 0xff;
        fixture.imageServer.expect(requestTo(IMAGE_URL))
                .andRespond(withSuccess(oversized, MediaType.IMAGE_JPEG));

        assertImageEmpty(fixture);
        fixture.verify();
    }

    @Test
    void querySingleCodeShouldSanitizeImageTransportFailure() {
        Fixture fixture = fixture();
        expectSinglePage(fixture);
        fixture.imageServer.expect(requestTo(IMAGE_URL)).andRespond(withException(
                new SocketTimeoutException("HKP-SECRET-TOKEN at " + IMAGE_URL)));

        assertThatThrownBy(() -> fixture.service.queryCodeImages(ORDER_CODE))
                .isInstanceOfSatisfying(BizException.class, exception -> {
                    assertThat(exception.code()).isEqualTo("ZHIYOUBAO_CODE_IMAGE_FETCH_FAILED");
                    assertThat(exception.getMessage()).doesNotContain("HKP-SECRET", "gmCheckCode", "HKP-QR-TOKEN");
                });
        ArgumentCaptor<ThirdPartyApiCallLogRecord> logs = ArgumentCaptor.forClass(ThirdPartyApiCallLogRecord.class);
        verify(fixture.logs).save(logs.capture());
        assertThat(logs.getValue().errorMessage()).isEqualTo("智游宝入园码图片获取失败");
        fixture.verify();
    }

    @Test
    void queryMultiCodeShouldKeepScenicSearchAndDeduplicationInsteadOfSingleImageFallback() throws Exception {
        Fixture fixture = fixture();
        fixture.pageServer.expect(requestTo(PAGE_URL)).andRespond(withSuccess("""
                <img id="img" src="gmCheckCode.htm?HKP-UNUSED-IMAGE">
                <div class="swiper-slide btn-scenic" data-id="HKP-DETAIL-001" data-gmcode="HKP-GM-CODE">HKP成人票<p>凯蒂猫家园</p></div>
                """, new MediaType("text", "html", StandardCharsets.UTF_8)));
        fixture.pageServer.expect(requestTo("https://boss.zhiyoubao.com/boss/gm/code/searchData.htm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string("orderDetailId=HKP-DETAIL-001&gmCode=HKP-GM-CODE"))
                .andRespond(withSuccess("""
                        {"isSuccess":true,"result":[
                          {"assistCheckNo":"HKP-ASSIST-001","orderAuthId":"HKP-AUTH-001","checkStatus":"un_check","checkStatusStr":"未核销"},
                          {"assistCheckNo":"HKP-ASSIST-001","orderAuthId":"HKP-AUTH-001"},
                          {"assistCheckNo":"HKP-ASSIST-002","orderAuthId":"HKP-AUTH-002","checkStatus":"checked","checkStatusStr":"已核销"}
                        ]}
                        """, MediaType.APPLICATION_JSON));
        byte[] jpeg = imageBytes("jpeg");
        fixture.pageServer.expect(requestTo("https://boss.zhiyoubao.com/boss/gmCheckCode.htm?HKP-GM-CODE@@HKP-ASSIST-001"))
                .andRespond(withSuccess(jpeg, MediaType.IMAGE_JPEG));
        fixture.pageServer.expect(requestTo("https://boss.zhiyoubao.com/boss/gmCheckCode.htm?HKP-GM-CODE@@HKP-ASSIST-001"))
                .andRespond(withSuccess(jpeg, MediaType.IMAGE_JPEG));
        fixture.pageServer.expect(requestTo("https://boss.zhiyoubao.com/boss/gmCheckCode.htm?HKP-GM-CODE@@HKP-ASSIST-002"))
                .andRespond(withSuccess(jpeg, MediaType.IMAGE_JPEG));

        ZhiyoubaoCodeImagesResponse response = fixture.service.queryCodeImages(ORDER_CODE);

        assertThat(response.items()).hasSize(2);
        assertThat(response.items()).extracting(ZhiyoubaoCodeImageItem::assistCheckNo)
                .containsExactly("HKP-ASSIST-001", "HKP-ASSIST-002");
        assertThat(response.items().get(0).title()).isEqualTo("HKP成人票");
        assertThat(response.items().get(0).orderDetailId()).isEqualTo("HKP-DETAIL-001");
        assertThat(response.items().get(1).checkStatus()).isEqualTo("checked");
        fixture.verify();
    }

    private static void assertImageEmpty(Fixture fixture) {
        assertThatThrownBy(() -> fixture.service.queryCodeImages(ORDER_CODE))
                .isInstanceOfSatisfying(BizException.class,
                        exception -> assertThat(exception.code()).isEqualTo("ZHIYOUBAO_CODE_IMAGE_EMPTY"));
    }

    private static void expectSinglePage(Fixture fixture) {
        fixture.pageServer.expect(requestTo(PAGE_URL)).andRespond(withSuccess(
                "<html><img id=\"img\" src=\"gmCheckCode.htm?HKP-QR-TOKEN\" style=\"width:100%\"></html>",
                MediaType.TEXT_HTML));
    }

    private static byte[] imageBytes(String format) throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, output)).isTrue();
        return output.toByteArray();
    }

    private static Fixture fixture() {
        ZhiyoubaoGatewayClient gateway = mock(ZhiyoubaoGatewayClient.class);
        ThirdPartyApiCallLogRepository logs = mock(ThirdPartyApiCallLogRepository.class);
        when(gateway.queryShortImgUrl(ORDER_CODE)).thenReturn(new ZhiyoubaoGatewayResponse(
                "QUERY_SHORT_IMG_URL_RES", "0", "成功", "", Map.of("img", SHORT_URL)));
        when(gateway.queryImgUrl(ORDER_CODE)).thenReturn(new ZhiyoubaoGatewayResponse(
                "QUERY_IMG_URL_RES", "0", "成功", "", Map.of("img", PAGE_URL)));
        ZhiyoubaoShortLinkCodeImageService service = new ZhiyoubaoShortLinkCodeImageService(
                gateway, new ZhiyoubaoApiProperties(), logs, new ObjectMapper());
        RestClient.Builder pageBuilder = RestClient.builder();
        MockRestServiceServer pageServer = MockRestServiceServer.bindTo(pageBuilder).build();
        RestClient.Builder imageBuilder = RestClient.builder();
        MockRestServiceServer imageServer = MockRestServiceServer.bindTo(imageBuilder).build();
        ReflectionTestUtils.setField(service, "pageRestClient", pageBuilder.build());
        ReflectionTestUtils.setField(service, "codeImageRestClient", imageBuilder.build());
        return new Fixture(service, logs, pageServer, imageServer);
    }

    private record Fixture(ZhiyoubaoShortLinkCodeImageService service, ThirdPartyApiCallLogRepository logs,
                           MockRestServiceServer pageServer, MockRestServiceServer imageServer) {
        void verify() {
            pageServer.verify();
            imageServer.verify();
        }
    }
}
