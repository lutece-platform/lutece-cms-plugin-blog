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

import java.util.Date;
import java.util.List;

import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.business.BlogHome;
import fr.paris.lutece.plugins.blog.business.DocContentHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublication;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublicationHome;
import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.page.PageHome;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.service.security.SecurityService;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Tells what a visitor of the site may see of the blogs: a post is public when it is not archived and one of its publications is current, in
 * a published portlet of a page the visitor may see (role of the page and of the portlet)
 */
public final class BlogVisibilityService
{
    /**
     * Private constructor
     */
    private BlogVisibilityService( )
    {
    }

    /**
     * Tells whether a post is visible to the visitor of the request
     *
     * @param blog
     *            the post
     * @param request
     *            the request of the visitor
     * @return true if the post is published in a place the visitor may see
     */
    public static boolean isBlogVisible( Blog blog, HttpServletRequest request )
    {
        if ( blog == null || blog.isArchived( ) )
        {
            return false;
        }
        Date now = new Date( );
        return BlogPublicationHome.getDocPublicationByIdDoc( blog.getId( ) ).stream( ).anyMatch( pub -> isPublicationVisible( pub, request, now ) );
    }

    /**
     * Tells whether a file of the posts is visible to the visitor of the request: it is attached to a post the visitor may see
     *
     * @param nIdDocument
     *            the file id
     * @param request
     *            the request of the visitor
     * @return true if the file belongs to a visible post
     */
    public static boolean isDocumentVisible( int nIdDocument, HttpServletRequest request )
    {
        List<Integer> listBlogIds = DocContentHome.getBlogIdsByDocument( nIdDocument );
        return listBlogIds.stream( ).anyMatch( nIdBlog -> isBlogVisible( BlogHome.findByPrimaryKey( nIdBlog ), request ) );
    }

    /**
     * Tells whether a publication is current and placed where the visitor of the request may see it
     *
     * @param publication
     *            the publication
     * @param request
     *            the request of the visitor
     * @param now
     *            the current date
     * @return true if the publication period includes now, the portlet is published and its page and itself are not reserved to a role the
     *         visitor does not hold
     */
    public static boolean isPublicationVisible( BlogPublication publication, HttpServletRequest request, Date now )
    {
        if ( publication == null || publication.getDateBeginPublishing( ) == null || publication.getDateBeginPublishing( ).after( now )
                || ( publication.getDateEndPublishing( ) != null && !publication.getDateEndPublishing( ).after( now ) ) )
        {
            return false;
        }
        Portlet portlet = PortletHome.findByPrimaryKey( publication.getIdPortlet( ) );
        if ( portlet == null || portlet.getStatus( ) != Portlet.STATUS_PUBLISHED || !isRoleHeld( portlet.getRole( ), request ) )
        {
            return false;
        }
        Page page = PageHome.getPageWithoutImageContent( portlet.getPageId( ) );
        return page != null && isRoleHeld( page.getRole( ), request );
    }

    /**
     * Tells whether the visitor holds the role a page or a portlet is reserved to
     *
     * @param strRole
     *            the role, or none
     * @param request
     *            the request of the visitor
     * @return true if no role is needed or the visitor holds it
     */
    private static boolean isRoleHeld( String strRole, HttpServletRequest request )
    {
        if ( strRole == null || strRole.isEmpty( ) || Page.ROLE_NONE.equals( strRole ) || !SecurityService.isAuthenticationEnable( ) )
        {
            return true;
        }
        return request != null && SecurityService.getInstance( ).isUserInRole( request, strRole );
    }
}
