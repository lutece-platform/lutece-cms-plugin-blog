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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.blog.TestUtils;
import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.business.BlogHome;
import fr.paris.lutece.plugins.blog.business.DocContent;
import fr.paris.lutece.plugins.blog.business.DocContentHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;

/**
 * The file servlet serves a visitor the files of the public posts only; the back office of the blogs gets every file, not kept by the caches
 */
public class BlogFileServletTest extends LuteceTestCase
{
    private static final String RIGHT_MANAGE_BLOG = "BLOG_MANAGEMENT";

    private Blog _blog;
    private DocContent _doc;

    @BeforeEach
    @Override
    protected void setUp( ) throws Exception
    {
        super.setUp( );
        _blog = TestUtils.createTestBlog( );
        _doc = new DocContent( );
        _doc.setTextValue( "draft.pdf" );
        _doc.setContentType( newContentType( ) );
        _doc.setValueContentType( "application/pdf" );
        _doc.setBinaryValue( new byte [ ] {
                1
        } );
        DocContentHome.create( _doc );
        DocContentHome.insertInBlog( _blog.getId( ), _doc.getId( ), 1 );
    }

    @AfterEach
    @Override
    protected void tearDown( ) throws Exception
    {
        DocContentHome.remove( _blog.getId( ) );
        DocContentHome.removeById( _doc.getId( ) );
        BlogHome.remove( _blog.getId( ) );
        super.tearDown( );
    }

    @Test
    public void testFileOfADraftIsNotServedToAVisitor( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( BlogFileServlet.PARAMETER_ID_FILE, String.valueOf( _doc.getId( ) ) );
        RecordingResponse response = new RecordingResponse( );
        new BlogFileServlet( ).processRequest( request, response );
        assertEquals( 404, response._nError, "file of a draft" );
    }

    @Test
    public void testFileOfADraftIsServedToTheBackOffice( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( BlogFileServlet.PARAMETER_ID_FILE, String.valueOf( _doc.getId( ) ) );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), RIGHT_MANAGE_BLOG );
        RecordingResponse response = new RecordingResponse( );
        new BlogFileServlet( ).processRequest( request, response );
        assertEquals( 0, response._nError, "the back office of the blogs gets the file" );
        assertEquals( "private, no-store", response._mapHeaders.get( "Cache-Control" ), "not kept by the caches" );
    }

    /**
     * A response keeping the error sent and the headers written
     */
    private static class RecordingResponse extends MockHttpServletResponse
    {
        private int _nError;
        private final java.util.Map<String, String> _mapHeaders = new java.util.HashMap<>( );

        @Override
        public void sendError( int nError )
        {
            _nError = nError;
        }

        @Override
        public void setHeader( String strName, String strValue )
        {
            _mapHeaders.put( strName, strValue );
        }

        @Override
        public void addHeader( String strName, String strValue )
        {
            _mapHeaders.put( strName, strValue );
        }

        @Override
        public jakarta.servlet.ServletOutputStream getOutputStream( )
        {
            return new jakarta.servlet.ServletOutputStream( )
            {
                @Override
                public void write( int b )
                {
                    // the content is not checked
                }

                @Override
                public boolean isReady( )
                {
                    return true;
                }

                @Override
                public void setWriteListener( jakarta.servlet.WriteListener listener )
                {
                    // not used
                }
            };
        }
    }

    private static fr.paris.lutece.plugins.blog.business.ContentType newContentType( )
    {
        fr.paris.lutece.plugins.blog.business.ContentType contentType = new fr.paris.lutece.plugins.blog.business.ContentType( );
        contentType.setIdContentType( 2 );
        return contentType;
    }
}
