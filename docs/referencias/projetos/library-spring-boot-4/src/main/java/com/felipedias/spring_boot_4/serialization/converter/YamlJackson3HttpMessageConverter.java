package com.felipedias.spring_boot_4.serialization.converter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The type Yaml jackson 3 http message converter.
 */
public final class YamlJackson3HttpMessageConverter
        implements HttpMessageConverter<Object> {

    /**
     * The constant APPLICATION_YAML.
     */
    public static final MediaType APPLICATION_YAML =
            MediaType.parseMediaType("application/x-yaml");

    private YAMLMapper mapper;

    /**
     * Instantiates a new Yaml jackson 3 http message converter.
     */
    public YamlJackson3HttpMessageConverter() {
        this.mapper = YAMLMapper.builder()
                .serializationInclusion(JsonInclude.Include.NON_NULL)
                .build();
    }

    /**
     * Can read boolean.
     *
     * @param clazz     the clazz
     * @param mediaType the media type
     * @return the boolean
     */
    @Override
    public boolean canRead(Class<?> clazz, MediaType mediaType) {
        return APPLICATION_YAML.includes(mediaType);
    }

    /**
     * Can write boolean.
     *
     * @param clazz     the clazz
     * @param mediaType the media type
     * @return the boolean
     */
    @Override
    public boolean canWrite(Class<?> clazz, MediaType mediaType) {
        return APPLICATION_YAML.includes(mediaType);
    }

    /**
     * Gets supported media types.
     *
     * @return the supported media types
     */
    @Override
    public List<MediaType> getSupportedMediaTypes() {
        return List.of(APPLICATION_YAML);
    }

    /**
     * Read object.
     *
     * @param clazz        the clazz
     * @param inputMessage the input message
     * @return the object
     * @throws IOException                     the io exception
     * @throws HttpMessageNotReadableException the http message not readable exception
     */
    @Override
    public Object read(Class<?> clazz, HttpInputMessage inputMessage)
            throws IOException, HttpMessageNotReadableException {

        return mapper.readValue(
                inputMessage.getBody(),
                clazz
        );
    }

    /**
     * Write.
     *
     * @param object        the object
     * @param contentType   the content type
     * @param outputMessage the output message
     * @throws IOException                     the io exception
     * @throws HttpMessageNotWritableException the http message not writable exception
     */
    @Override
    public void write(
            Object object,
            MediaType contentType,
            HttpOutputMessage outputMessage)
            throws IOException, HttpMessageNotWritableException {

        outputMessage.getHeaders()
                .setContentType(APPLICATION_YAML);
        outputMessage.getHeaders()
                .setAcceptCharset(List.of(StandardCharsets.UTF_8));

        mapper.writeValue(
                outputMessage.getBody(),
                object
        );
    }
}
