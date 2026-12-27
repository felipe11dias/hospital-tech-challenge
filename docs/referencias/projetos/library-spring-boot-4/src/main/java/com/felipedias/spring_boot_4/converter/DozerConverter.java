package com.felipedias.spring_boot_4.converter;

import java.util.ArrayList;
import java.util.List;

import com.github.dozermapper.core.DozerBeanMapperBuilder;
import com.github.dozermapper.core.Mapper;

/**
 * The type Dozer converter.
 */
public class DozerConverter {
	
	private static Mapper mapper = DozerBeanMapperBuilder.buildDefault();

    /**
     * Parse object d.
     *
     * @param <O>         the type parameter
     * @param <D>         the type parameter
     * @param origin      the origin
     * @param destination the destination
     * @return the d
     */
    public static <O, D> D parseObject(O origin, Class<D> destination) {
		return mapper.map(origin, destination);
	}

    /**
     * Parse list objects list.
     *
     * @param <O>         the type parameter
     * @param <D>         the type parameter
     * @param origin      the origin
     * @param destination the destination
     * @return the list
     */
    public static <O, D> List<D> parseListObjects(List<O> origin, Class<D> destination) {
		List<D> destinationObjects = new ArrayList<D>();
		for (Object o : origin) {
			destinationObjects.add(mapper.map(o, destination));
		}
		return destinationObjects;
	}
}
