/*
 * Copyright (c) 2002-2026, City of Paris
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.blog.service.BlogAjaxTokenService;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * The AJAX requests of the post screen need the right of the blogs, the POST method and the token of the session
 */
public class BlogAjaxSecurityTest extends LuteceTestCase
{
    private static final String RIGHT_MANAGE_BLOG = "BLOG_MANAGEMENT";
    private static final String ACCESS_DENIED = "ACCESS_DENIED";

    // BlogPublicationJspBean extends BlogJspBean: the bean is chosen by its name
    @Inject
    @Named( "blogJspBean" )
    private BlogJspBean _bean;

    @Test
    public void testTokenNeedsPostAndHeader( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String strToken = BlogAjaxTokenService.getToken( request );
        assertEquals( strToken, BlogAjaxTokenService.getToken( request ), "one token for the session" );

        request.setMethod( "GET" );
        request.addHeader( BlogAjaxTokenService.HEADER_TOKEN, strToken );
        assertFalse( BlogAjaxTokenService.isValid( request ), "GET refused" );

        MockHttpServletRequest requestNoHeader = new MockHttpServletRequest( );
        requestNoHeader.setMethod( "POST" );
        assertFalse( BlogAjaxTokenService.isValid( requestNoHeader ), "POST without token refused" );

        request.setMethod( "POST" );
        assertTrue( BlogAjaxTokenService.isValid( request ), "POST with the token of the session accepted" );
    }

    @Test
    public void testAjaxWithoutTheRightIsRefused( )
    {
        MockHttpServletRequest request = newAjaxRequest( );
        AdminUserUtils.registerAdminUser( request, new AdminUser( ) );
        request.addHeader( BlogAjaxTokenService.HEADER_TOKEN, BlogAjaxTokenService.getToken( request ) );
        assertTrue( _bean.doAddTag( request ).contains( ACCESS_DENIED ), "user without the right of the blogs" );
    }

    @Test
    public void testAjaxByGetIsRefused( )
    {
        MockHttpServletRequest request = newAjaxRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), RIGHT_MANAGE_BLOG );
        request.addHeader( BlogAjaxTokenService.HEADER_TOKEN, BlogAjaxTokenService.getToken( request ) );
        request.setMethod( "GET" );
        assertTrue( _bean.doAddTag( request ).contains( ACCESS_DENIED ), "GET" );
    }

    @Test
    public void testAjaxWithoutTokenIsRefused( )
    {
        MockHttpServletRequest request = newAjaxRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), RIGHT_MANAGE_BLOG );
        assertTrue( _bean.doAddTag( request ).contains( ACCESS_DENIED ), "no token" );
        assertTrue( _bean.doRemoveTag( request ).contains( ACCESS_DENIED ), "no token" );
        assertTrue( _bean.updateContentType( request ).contains( ACCESS_DENIED ), "no token" );
    }





    private MockHttpServletRequest newAjaxRequest( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.addParameter( "tag_doc", "1" );
        request.addParameter( "id", "0" );
        request.addParameter( "idType", "1" );
        return request;
    }
}
