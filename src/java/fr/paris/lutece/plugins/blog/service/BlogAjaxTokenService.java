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
package fr.paris.lutece.plugins.blog.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Token of the AJAX requests of the blog back office screens (attachments, tags, posts of a list portlet). These requests change the state of
 * the session or of the database: they are sent by POST with the token of the session in a header, which a page of another site can neither
 * read nor send. The token is kept for the session: the screens send several requests from the same page.
 */
public final class BlogAjaxTokenService
{
    /** The header carrying the token */
    public static final String HEADER_TOKEN = "X-Blog-Token";

    /** The mark of the token in the models of the screens */
    public static final String MARK_AJAX_TOKEN = "blog_ajax_token";

    private static final String SESSION_ATTRIBUTE_TOKEN = "blog.ajaxToken";
    private static final String METHOD_POST = "POST";
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom( );

    /**
     * Private constructor
     */
    private BlogAjaxTokenService( )
    {
    }

    /**
     * Gets the token of the session, created if needed
     *
     * @param request
     *            the request
     * @return the token
     */
    public static String getToken( HttpServletRequest request )
    {
        HttpSession session = request.getSession( true );
        Object token = session.getAttribute( SESSION_ATTRIBUTE_TOKEN );
        if ( token instanceof String )
        {
            return (String) token;
        }
        byte [ ] bytes = new byte [ TOKEN_BYTES];
        RANDOM.nextBytes( bytes );
        String strToken = Base64.getUrlEncoder( ).withoutPadding( ).encodeToString( bytes );
        session.setAttribute( SESSION_ATTRIBUTE_TOKEN, strToken );
        return strToken;
    }

    /**
     * Tells whether a request changing the state is legitimate: sent by POST, with the token of the session in the header
     *
     * @param request
     *            the request
     * @return true if the request is a POST carrying the token of its session
     */
    public static boolean isValid( HttpServletRequest request )
    {
        if ( !METHOD_POST.equalsIgnoreCase( request.getMethod( ) ) )
        {
            return false;
        }
        HttpSession session = request.getSession( false );
        Object expected = ( session != null ) ? session.getAttribute( SESSION_ATTRIBUTE_TOKEN ) : null;
        String strToken = request.getHeader( HEADER_TOKEN );
        return ( expected instanceof String ) && ( strToken != null )
                && MessageDigest.isEqual( ( (String) expected ).getBytes( StandardCharsets.UTF_8 ), strToken.getBytes( StandardCharsets.UTF_8 ) );
    }
}
