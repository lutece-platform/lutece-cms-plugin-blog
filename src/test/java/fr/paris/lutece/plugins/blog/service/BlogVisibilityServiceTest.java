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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.blog.TestUtils;
import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.business.BlogHome;
import fr.paris.lutece.plugins.blog.business.DocContent;
import fr.paris.lutece.plugins.blog.business.DocContentHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogListPortlet;
import fr.paris.lutece.plugins.blog.business.portlet.BlogListPortletHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublication;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublicationHome;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * A visitor sees a post, and its files, only while it is published in a published portlet; the files of a removed post are removed
 */
public class BlogVisibilityServiceTest extends LuteceTestCase
{
    private Blog _blog;
    private BlogListPortlet _portlet;
    private DocContent _doc;

    @BeforeEach
    @Override
    protected void setUp( ) throws Exception
    {
        super.setUp( );
        _blog = TestUtils.createTestBlog( );

        _doc = new DocContent( );
        _doc.setTextValue( "visibility-test.pdf" );
        fr.paris.lutece.plugins.blog.business.ContentType contentType = new fr.paris.lutece.plugins.blog.business.ContentType( );
        contentType.setIdContentType( 2 );
        _doc.setContentType( contentType );
        _doc.setValueContentType( "application/pdf" );
        _doc.setBinaryValue( new byte [ ] {
                1, 2, 3
        } );
        DocContentHome.create( _doc );
        DocContentHome.insertInBlog( _blog.getId( ), _doc.getId( ), 1 );

        _portlet = new BlogListPortlet( );
        _portlet.setPageId( PortalService.getRootPageId( ) );
        _portlet.setName( "visibility test" );
        _portlet.setStyleId( 0 );
        _portlet.setColumn( 1 );
        _portlet.setOrder( 1 );
        _portlet.setStatus( Portlet.STATUS_PUBLISHED );
        _portlet.setDisplayPortletTitle( 0 );
        _portlet.setArrayBlogs( new ArrayList<>( ) );
        BlogListPortletHome.getInstance( ).create( _portlet );
    }

    @AfterEach
    @Override
    protected void tearDown( ) throws Exception
    {
        BlogPublicationHome.removeByIdPortlet( _portlet.getId( ) );
        _portlet.remove( );
        if ( BlogHome.findByPrimaryKey( _blog.getId( ) ) != null )
        {
            BlogService.getInstance( ).deleteBlog( _blog.getId( ) );
        }
        DocContentHome.removeById( _doc.getId( ) );
        super.tearDown( );
    }

    @Test
    public void testUnpublishedPostAndFileAreNotVisible( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        assertFalse( BlogVisibilityService.isBlogVisible( _blog, request ), "draft" );
        assertFalse( BlogVisibilityService.isDocumentVisible( _doc.getId( ), request ), "file of a draft" );
    }

    @Test
    public void testPublishedPostAndFileAreVisible( )
    {
        publish( LocalDate.now( ).minusDays( 1 ), LocalDate.now( ).plusDays( 10 ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        assertTrue( BlogVisibilityService.isBlogVisible( _blog, request ), "published post" );
        assertTrue( BlogVisibilityService.isDocumentVisible( _doc.getId( ), request ), "file of a published post" );
    }

    @Test
    public void testFuturePublicationIsNotVisible( )
    {
        publish( LocalDate.now( ).plusDays( 30 ), LocalDate.now( ).plusDays( 60 ) );
        assertFalse( BlogVisibilityService.isDocumentVisible( _doc.getId( ), new MockHttpServletRequest( ) ) );
    }

    @Test
    public void testUnpublishedPortletHidesThePost( )
    {
        publish( LocalDate.now( ).minusDays( 1 ), LocalDate.now( ).plusDays( 10 ) );
        _portlet.setStatus( Portlet.STATUS_UNPUBLISHED );
        PortletHome.updateStatus( _portlet, Portlet.STATUS_UNPUBLISHED );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        assertFalse( BlogVisibilityService.isBlogVisible( _blog, request ), "post of an unpublished portlet" );
        assertFalse( BlogVisibilityService.isDocumentVisible( _doc.getId( ), request ), "file of a post of an unpublished portlet" );
    }

    @Test
    public void testArchivedPostIsNotVisible( )
    {
        publish( LocalDate.now( ).minusDays( 1 ), LocalDate.now( ).plusDays( 10 ) );
        BlogHome.updateBlogArchiveId( true, _blog.getId( ) );
        assertFalse( BlogVisibilityService.isDocumentVisible( _doc.getId( ), new MockHttpServletRequest( ) ) );
    }

    @Test
    public void testFilesAreRemovedWithTheirPost( )
    {
        BlogService.getInstance( ).deleteBlog( _blog.getId( ) );
        assertNull( DocContentHome.getDocsContent( _doc.getId( ) ), "the file of a removed post is removed" );
    }

    @Test
    public void testFileTakenOffThePostIsRemoved( )
    {
        Blog blog = BlogService.getInstance( ).loadBlog( _blog.getId( ) );
        List<DocContent> listNoDoc = new ArrayList<>( );
        blog.setVersion( blog.getVersion( ) + 1 );
        BlogService.getInstance( ).updateBlog( blog, listNoDoc );
        assertNull( DocContentHome.getDocsContent( _doc.getId( ) ), "the file taken off the post is removed" );
    }

    private void publish( LocalDate begin, LocalDate end )
    {
        BlogPublication publication = new BlogPublication( );
        publication.setIdBlog( _blog.getId( ) );
        publication.setIdPortlet( _portlet.getId( ) );
        publication.setDateBeginPublishing( Date.valueOf( begin ) );
        publication.setDateEndPublishing( Date.valueOf( end ) );
        BlogPublicationHome.create( publication );
    }
}
