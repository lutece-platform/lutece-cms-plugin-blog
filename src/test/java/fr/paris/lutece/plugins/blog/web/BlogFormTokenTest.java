/*
 * Copyright (c) 2002-2021, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.blog.web;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The forms of the list and of the publication screen carry only the token that the core adds, the one of the view: the actions they post must accept it
 */
public class BlogFormTokenTest extends LuteceTestCase
{
    @Test
    public void testActionsOfTheListAcceptTheTokenOfTheView( )
    {
        String strToken = getViewToken( BlogJspBean.class, "manageBlogs" );

        assertEquals( strToken, getActionToken( BlogJspBean.class, "duplicateBlog" ) );
        assertEquals( strToken, getActionToken( BlogJspBean.class, "form_checkbox_action" ) );
    }

    @Test
    public void testActionsOfThePublicationAcceptTheTokenOfTheView( )
    {
        String strToken = getViewToken( BlogPublicationJspBean.class, "manageBlogsPublication" );

        assertEquals( strToken, getActionToken( BlogPublicationJspBean.class, "publishDocument" ) );
        assertEquals( strToken, getActionToken( BlogPublicationJspBean.class, "unPublishDocument" ) );
    }

    private static String getViewToken( Class<?> clazz, String strView )
    {
        View view = Arrays.stream( clazz.getDeclaredMethods( ) ).map( m -> m.getAnnotation( View.class ) )
                .filter( v -> v != null && v.value( ).equals( strView ) ).findFirst( ).orElseThrow( );

        return view.securityTokenAction( ).isEmpty( ) ? view.value( ) : view.securityTokenAction( );
    }

    private static String getActionToken( Class<?> clazz, String strAction )
    {
        Action action = Arrays.stream( clazz.getDeclaredMethods( ) ).map( m -> m.getAnnotation( Action.class ) )
                .filter( a -> a != null && a.value( ).equals( strAction ) ).findFirst( ).orElseThrow( );

        return action.securityTokenAction( ).isEmpty( ) ? action.value( ) : action.securityTokenAction( );
    }
}
